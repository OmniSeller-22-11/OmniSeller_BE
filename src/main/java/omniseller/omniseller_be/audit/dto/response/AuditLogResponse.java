package omniseller.omniseller_be.audit.dto.response;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditLogResponse(
    Long id,
    String actionType,
    String description,
    UUID membershipId,
    String memberName,
    String memberRole,
    UUID shopId,
    Map<String, Object> beforeValue,
    Map<String, Object> afterValue,
    String ipAddress,
    Instant createdAt
) {}
