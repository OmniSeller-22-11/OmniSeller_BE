package omniseller.omniseller_be.ai.dto.context;

public record AiRuleHit(
    String code,
    String phrase,
    String severity,
    String scope,
    String source,
    String replacement
) {
}
