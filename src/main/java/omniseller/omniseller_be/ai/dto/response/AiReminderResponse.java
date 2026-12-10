package omniseller.omniseller_be.ai.dto.response;

import omniseller.omniseller_be.ai.radar.RadarEvidence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AiReminderResponse(
    UUID id,
    String reminderType,
    String severity,
    UUID targetProductId,
    String title,
    String subtitle,
    String actionLabel,
    String status,
    Instant createdAt,
    Instant resolvedAt,
    UUID shopId,
    String targetKey,
    Long impactWeekly,
    BigDecimal confidence,
    Long score,
    String impactBasis,
    String suggestion,
    String actionPath,
    List<RadarEvidence> signals,
    Instant snoozedUntil,
    boolean prepared
) {

    public AiReminderResponse withPrepared(boolean value) {
        return new AiReminderResponse(id, reminderType, severity, targetProductId, title, subtitle, actionLabel, status,
            createdAt, resolvedAt, shopId, targetKey, impactWeekly, confidence, score, impactBasis, suggestion,
            actionPath, signals, snoozedUntil, value);
    }
}
