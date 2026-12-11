package omniseller.omniseller_be.ai.config;

import java.util.Map;

public record AiBudgetEmailTemplate(
    String subject,
    String html,
    String text,
    Map<String, String> periods,
    Map<String, String> levels
) {
}
