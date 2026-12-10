package omniseller.omniseller_be.billing.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.dto.payos.PaymentLink;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkState;
import omniseller.omniseller_be.billing.dto.payos.PaymentNotice;
import omniseller.omniseller_be.billing.service.PaymentGateway;
import omniseller.omniseller_be.billing.service.PayosSigner;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

@Service
public class PayosGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(PayosGateway.class);
    private static final String PROVIDER = "payos";
    private static final String CREATE_PATH = "/v2/payment-requests";
    private static final String STATE_PATH = "/v2/payment-requests/{id}";
    private static final String SUCCESS_CODE = "00";
    private static final String CLIENT_HEADER = "x-client-id";
    private static final String KEY_HEADER = "x-api-key";
    private static final String UNAVAILABLE = "Cổng thanh toán đang bận, thử lại sau ít phút";

    private final BillingProperties.Payos settings;
    private final PayosSigner signer;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public PayosGateway(BillingProperties properties, PayosSigner signer, ObjectMapper objectMapper) {
        this.settings = properties.payos();
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.restClient = settings == null ? null : buildRestClient(settings);
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public boolean configured() {
        return settings != null && settings.configured();
    }

    @Override
    public PaymentLink createLink(PaymentLinkRequest request) {
        requireConfigured();
        ObjectNode body = objectMapper.createObjectNode();
        body.put("orderCode", request.orderCode());
        body.put("amount", request.amount());
        body.put("description", request.description());
        body.put("cancelUrl", request.cancelUrl());
        body.put("returnUrl", request.returnUrl());
        body.put("expiredAt", request.expiresAt().getEpochSecond());
        ObjectNode item = body.putArray("items").addObject();
        item.put("name", request.itemName());
        item.put("quantity", 1);
        item.put("price", request.amount());
        body.put("signature", signer.signPaymentRequest(request));
        JsonNode data = call(() -> restClient.post()
            .uri(CREATE_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(write(body).getBytes(StandardCharsets.UTF_8))
            .retrieve()
            .body(String.class));
        String checkoutUrl = data.path("checkoutUrl").asText("");
        if (checkoutUrl.isBlank()) {
            throw new ServiceUnavailableException(UNAVAILABLE);
        }
        return new PaymentLink(data.path("paymentLinkId").asText(null), checkoutUrl);
    }

    @Override
    public Optional<PaymentNotice> readWebhook(JsonNode payload) {
        JsonNode data = payload == null ? null : payload.get("data");
        String signature = payload == null ? null : payload.path("signature").asText(null);
        if (!configured() || !signer.verify(data, signature)) {
            throw new BadRequestException("Chữ ký webhook không hợp lệ");
        }
        if (!data.hasNonNull("orderCode")) {
            return Optional.empty();
        }
        boolean success = SUCCESS_CODE.equals(payload.path("code").asText())
            && SUCCESS_CODE.equals(data.path("code").asText(SUCCESS_CODE));
        return Optional.of(new PaymentNotice(data.path("orderCode").asLong(), data.path("amount").asLong(),
            data.path("reference").asText(null), success));
    }

    @Override
    public PaymentLinkState fetchState(long orderCode) {
        requireConfigured();
        JsonNode data = call(() -> restClient.get()
            .uri(STATE_PATH, orderCode)
            .retrieve()
            .body(String.class));
        JsonNode transactions = data.path("transactions");
        String reference = transactions.isArray() && !transactions.isEmpty()
            ? transactions.get(0).path("reference").asText(null)
            : null;
        return new PaymentLinkState(data.path("status").asText(""), data.path("amountPaid").asLong(0), reference);
    }

    private JsonNode call(RemoteCall remote) {
        String raw;
        try {
            raw = remote.run();
        } catch (RestClientException e) {
            log.warn("PayOS request failed: {}", e.getMessage());
            throw new ServiceUnavailableException(UNAVAILABLE);
        }
        JsonNode envelope = read(raw);
        if (!SUCCESS_CODE.equals(envelope.path("code").asText())) {
            log.warn("PayOS rejected request: code={} desc={}", envelope.path("code").asText(),
                envelope.path("desc").asText());
            throw new ServiceUnavailableException(UNAVAILABLE);
        }
        return envelope.path("data");
    }

    private void requireConfigured() {
        if (!configured()) {
            throw new ServiceUnavailableException("Chưa cấu hình cổng thanh toán PayOS");
        }
    }

    private JsonNode read(String raw) {
        try {
            return raw == null ? objectMapper.createObjectNode() : objectMapper.readTree(raw);
        } catch (JsonProcessingException e) {
            throw new ServiceUnavailableException(UNAVAILABLE);
        }
    }

    private String write(JsonNode body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise PayOS request", e);
        }
    }

    private static RestClient buildRestClient(BillingProperties.Payos settings) {
        Duration timeout = Duration.ofSeconds(settings.timeoutSeconds());
        HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(timeout)
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        RestClient.Builder builder = RestClient.builder()
            .baseUrl(settings.baseUrl())
            .requestFactory(requestFactory);
        if (settings.configured()) {
            builder.defaultHeader(CLIENT_HEADER, settings.clientId())
                .defaultHeader(KEY_HEADER, settings.apiKey());
        }
        return builder.build();
    }

    @FunctionalInterface
    private interface RemoteCall {
        String run();
    }
}
