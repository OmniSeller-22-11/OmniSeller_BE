package omniseller.omniseller_be.ai.radar;

import java.math.BigDecimal;

public record RadarEvidence(
    String type,
    String title,
    long impactWeekly,
    BigDecimal confidence,
    String basis
) {
}
