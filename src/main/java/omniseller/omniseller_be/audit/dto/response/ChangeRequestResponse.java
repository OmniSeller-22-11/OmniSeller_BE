package omniseller.omniseller_be.audit.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ChangeRequestResponse(
    UUID id,
    UUID workspaceId,
    UUID membershipId,
    String targetType,
    UUID targetId,
    String fieldChanged,
    String beforeValue,
    String afterValue,
    String status,
    Instant createdAt,
    Instant confirmedAt
) {
}
