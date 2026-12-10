package omniseller.omniseller_be.common.dto;

public record ContentRuleHit(
    String code,
    String matched,
    int start,
    int end,
    String severity,
    String scope,
    String label,
    String source,
    String sourceUrl,
    String reason,
    String replacement
) {
}
