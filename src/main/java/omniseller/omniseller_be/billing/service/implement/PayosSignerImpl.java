package omniseller.omniseller_be.billing.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;
import omniseller.omniseller_be.billing.service.PayosSigner;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;

@Service
public class PayosSignerImpl implements PayosSigner {

    private static final String ALGORITHM = "HmacSHA256";
    private static final Set<String> EMPTY_VALUES = Set.of("null", "undefined");

    private final BillingProperties properties;
    private final ObjectMapper objectMapper;

    public PayosSignerImpl(BillingProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String signPaymentRequest(PaymentLinkRequest request) {
        String payload = "amount=" + request.amount()
            + "&cancelUrl=" + request.cancelUrl()
            + "&description=" + request.description()
            + "&orderCode=" + request.orderCode()
            + "&returnUrl=" + request.returnUrl();
        return hmac(payload);
    }

    @Override
    public String signData(JsonNode data) {
        Map<String, JsonNode> sorted = new TreeMap<>();
        data.properties().forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
        StringJoiner joiner = new StringJoiner("&");
        sorted.forEach((key, value) -> joiner.add(key + "=" + text(value)));
        return hmac(joiner.toString());
    }

    @Override
    public boolean verify(JsonNode data, String signature) {
        if (data == null || !data.isObject() || signature == null || signature.isBlank()) {
            return false;
        }
        byte[] expected = signData(data).getBytes(StandardCharsets.UTF_8);
        byte[] actual = signature.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    private String text(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return "";
        }
        if (value.isContainerNode()) {
            return writeSorted(value);
        }
        String raw = value.asText();
        return EMPTY_VALUES.contains(raw) ? "" : raw;
    }

    private String writeSorted(JsonNode value) {
        try {
            return objectMapper.writeValueAsString(sortKeys(value));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise PayOS data", e);
        }
    }

    private JsonNode sortKeys(JsonNode value) {
        if (value.isArray()) {
            ArrayNode array = objectMapper.createArrayNode();
            value.forEach(item -> array.add(sortKeys(item)));
            return array;
        }
        if (value.isObject()) {
            ObjectNode object = objectMapper.createObjectNode();
            List<String> keys = new ArrayList<>();
            value.fieldNames().forEachRemaining(keys::add);
            keys.stream().sorted().forEach(key -> object.set(key, sortKeys(value.get(key))));
            return object;
        }
        return value;
    }

    private String hmac(String payload) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(checksumKey().getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign PayOS payload", e);
        }
    }

    private String checksumKey() {
        String key = properties.payos() == null ? null : properties.payos().checksumKey();
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("PayOS checksum key is not configured");
        }
        return key;
    }
}
