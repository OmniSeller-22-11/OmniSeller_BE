package omniseller.omniseller_be.ai.dto.response;

import java.math.BigDecimal;

public record HealthItem(
    String title,
    String subtitle,
    long impactWeekly,
    BigDecimal confidence,
    String basis,
    String suggestion,
    String actionPath
) {
}
