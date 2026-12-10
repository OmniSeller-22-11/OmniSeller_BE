package omniseller.omniseller_be.billing.service.implement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.dto.payos.PaymentLink;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkState;
import omniseller.omniseller_be.billing.dto.payos.PaymentNotice;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ServiceUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayosGatewayTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, String> seen = new ConcurrentHashMap<>();
    private HttpServer server;
    private String createReply;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v2/payment-requests", exchange -> {
            seen.put("method", exchange.getRequestMethod());
            seen.put("path", exchange.getRequestURI().getPath());
            seen.put("client", String.valueOf(exchange.getRequestHeaders().getFirst("x-client-id")));
            seen.put("key", String.valueOf(exchange.getRequestHeaders().getFirst("x-api-key")));
            seen.put("body", new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String reply = "GET".equals(exchange.getRequestMethod())
                ? "{\"code\":\"00\",\"desc\":\"success\",\"data\":{\"orderCode\":100001,\"amount\":699000,"
                    + "\"amountPaid\":699000,\"status\":\"PAID\",\"transactions\":[{\"reference\":\"FT9\"}]}}"
                : createReply;
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void createLinkSendsSignedRequestWithCredentials() throws Exception {
        createReply = "{\"code\":\"00\",\"desc\":\"success\",\"data\":{\"paymentLinkId\":\"link-1\","
            + "\"checkoutUrl\":\"https://pay.payos.vn/web/link-1\",\"status\":\"PENDING\"}}";
        PayosSignerImpl signer = new PayosSignerImpl(properties(), objectMapper);
        PaymentLinkRequest request = new PaymentLinkRequest(100001, 699_000, "TT100001", "Gói Premium",
            "http://localhost:3000/settings/plans", "http://localhost:3000/settings/plans",
            Instant.ofEpochSecond(1_797_000_000L));

        PaymentLink link = gateway(signer).createLink(request);

        JsonNode body = objectMapper.readTree(seen.get("body"));
        assertEquals("POST", seen.get("method"));
        assertEquals("client", seen.get("client"));
        assertEquals("key", seen.get("key"));
        assertEquals(100001, body.path("orderCode").asLong());
        assertEquals(699_000, body.path("amount").asLong());
        assertEquals(1_797_000_000L, body.path("expiredAt").asLong());
        assertEquals(signer.signPaymentRequest(request), body.path("signature").asText());
        assertEquals("https://pay.payos.vn/web/link-1", link.checkoutUrl());
        assertEquals("link-1", link.linkId());
    }

    @Test
    void rejectedCreateBecomesServiceUnavailable() {
        createReply = "{\"code\":\"20\",\"desc\":\"Thông tin truyền lên không đúng\",\"data\":null}";
        PaymentLinkRequest request = new PaymentLinkRequest(100002, 699_000, "TT100002", "Gói Premium",
            "http://x", "http://x", Instant.ofEpochSecond(1_797_000_000L));

        assertThrows(ServiceUnavailableException.class,
            () -> gateway(new PayosSignerImpl(properties(), objectMapper)).createLink(request));
    }

    @Test
    void fetchStateReadsStatusAmountAndReference() {
        PaymentLinkState state = gateway(new PayosSignerImpl(properties(), objectMapper)).fetchState(100001);

        assertEquals("/v2/payment-requests/100001", seen.get("path"));
        assertTrue(state.paid());
        assertEquals(699_000, state.amountPaid());
        assertEquals("FT9", state.reference());
    }

    @Test
    void webhookIsAcceptedOnlyWithAValidSignature() {
        PayosSignerImpl signer = new PayosSignerImpl(properties(), objectMapper);
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("code", "00");
        payload.put("desc", "success");
        payload.put("success", true);
        ObjectNode data = payload.putObject("data");
        data.put("orderCode", 100001);
        data.put("amount", 699_000);
        data.put("reference", "FT1");
        data.put("code", "00");
        payload.put("signature", signer.signData(data));

        Optional<PaymentNotice> notice = gateway(signer).readWebhook(payload);

        assertTrue(notice.isPresent());
        assertTrue(notice.get().success());
        assertEquals(100001, notice.get().orderCode());
        data.put("amount", 1_000);
        assertThrows(BadRequestException.class, () -> gateway(signer).readWebhook(payload));
    }

    @Test
    void gatewayWithoutKeysIsNotConfigured() {
        BillingProperties properties = BillingFixtures.properties("");
        PayosGateway gateway = new PayosGateway(properties, new PayosSignerImpl(properties, objectMapper), objectMapper);

        assertFalse(gateway.configured());
        assertThrows(ServiceUnavailableException.class, () -> gateway.fetchState(1));
    }

    private PayosGateway gateway(PayosSignerImpl signer) {
        return new PayosGateway(properties(), signer, objectMapper);
    }

    private BillingProperties properties() {
        BillingProperties base = BillingFixtures.properties();
        BillingProperties.Payos payos = base.payos();
        return new BillingProperties(base.zone(), base.freePlanCode(), base.trialPlanCode(), base.trialDays(),
            base.graceDays(), base.yearlyMonths(), base.minChargeAmount(), base.paymentLinkTtlMinutes(),
            base.staleOrderGraceMinutes(), base.frontendUrl(), base.returnPath(), List.copyOf(base.allowedCycles()),
            new BillingProperties.Payos("http://127.0.0.1:" + server.getAddress().getPort(), payos.clientId(),
                payos.apiKey(), payos.checksumKey(), payos.descriptionPrefix(), payos.descriptionMaxLength(), 5));
    }
}
