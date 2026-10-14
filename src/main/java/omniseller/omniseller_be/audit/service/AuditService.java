package omniseller.omniseller_be.audit.service;

import omniseller.omniseller_be.audit.dto.response.AuditLogResponse;
import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.common.dto.PageResponse;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

public interface AuditService {

    PageResponse<AuditLogResponse> getActivityLog(UUID workspaceId, String membershipId,
                                                    String actionType, LocalDate from, LocalDate to,
                                                    String keyword, int page, int size);

    void logAction(UUID workspaceId, UUID membershipId, ActionType type,
                   UUID shopId, String description, Map<String, Object> before,
                   Map<String, Object> after, String ipAddress);
}
