package omniseller.omniseller_be.ai.dto;

import java.util.Map;

public record AiExchange(
    String provider,
    String model,
    String schemaName,
    Map<String, String> input,
    String requestJson,
    int status,
    String responseBody,
    long latencyMs
) {
}
