package omniseller.omniseller_be.ai.dto.gateway;

public record AiCompletion(
    String content,
    String finishReason,
    String refusal,
    int promptTokens,
    int completionTokens,
    int reasoningTokens,
    long latencyMs
) {
}
