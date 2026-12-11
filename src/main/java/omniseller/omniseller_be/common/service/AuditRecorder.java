package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.audit.enums.ActionType;

import java.util.Map;
import java.util.UUID;

public interface AuditRecorder {

    void record(UUID workspaceId, ActionType type, UUID shopId, String description, Map<String, Object> before,
                Map<String, Object> after);
}
