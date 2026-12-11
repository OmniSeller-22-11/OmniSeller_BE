package omniseller.omniseller_be.ai.dto;

public record AiExchange(
    String provider,
    String model,
    String template,
    Object input,
    String requestJson,
    int status,
    String responseBody,
    long latencyMs
) {
}
