package omniseller.omniseller_be.ai.dto.response;

import java.time.Instant;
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
    Instant resolvedAt
) {
}
