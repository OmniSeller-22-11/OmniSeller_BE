package omniseller.omniseller_be.content.rules;

import java.time.LocalDate;
import java.util.List;

public record ContentRulePack(
    String version,
    LocalDate effectiveFrom,
    String reviewNote,
    List<Rule> rules
) {

    public record Rule(
        String code,
        String scope,
        String severity,
        String label,
        String source,
        String sourceUrl,
        String reason,
        List<RulePattern> patterns
    ) {
    }

    public record RulePattern(
        String regex,
        String replacement
    ) {
    }
}
