package omniseller.omniseller_be.ai.dto.gateway;

import java.math.BigDecimal;

public record AiUsage(
    int promptTokens,
    int completionTokens,
    int reasoningTokens,
    long latencyMs,
    BigDecimal costUsd
) {

    public static final AiUsage NONE = new AiUsage(0, 0, 0, 0, BigDecimal.ZERO);

    public AiUsage plus(AiUsage other) {
        return new AiUsage(
            promptTokens + other.promptTokens,
            completionTokens + other.completionTokens,
            reasoningTokens + other.reasoningTokens,
            latencyMs + other.latencyMs,
            costUsd.add(other.costUsd));
    }
}
