package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

public record RadarSignal(
    ReminderType type,
    Severity severity,
    String targetKey,
    UUID shopId,
    UUID productId,
    String title,
    String subtitle,
    String suggestion,
    String actionLabel,
    String actionPath,
    long impactWeekly,
    BigDecimal confidence,
    String basis
) {

    public long score() {
        return confidence.multiply(BigDecimal.valueOf(impactWeekly)).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    public RadarEvidence evidence() {
        return new RadarEvidence(type.toJson(), title, impactWeekly, confidence, basis);
    }
}
