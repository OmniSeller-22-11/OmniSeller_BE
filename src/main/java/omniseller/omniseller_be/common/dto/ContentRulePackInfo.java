package omniseller.omniseller_be.common.dto;

import java.time.LocalDate;
import java.util.List;

public record ContentRulePackInfo(
    String version,
    LocalDate effectiveFrom,
    String reviewNote,
    List<String> labels,
    List<Rule> rules
) {

    public record Rule(String code, String scope, String severity, String label, String source) {
    }
}
