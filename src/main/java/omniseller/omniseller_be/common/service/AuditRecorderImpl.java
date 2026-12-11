package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditRecorderImpl implements AuditRecorder {

    private final AuditService auditService;

    public AuditRecorderImpl(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    public void record(UUID workspaceId, ActionType type, UUID shopId, String description, Map<String, Object> before,
                       Map<String, Object> after) {
        WorkspaceAccessHolder.get()
            .filter(access -> access.workspaceId().equals(workspaceId))
            .ifPresent(access -> auditService.logAction(workspaceId, access.membershipId(), type, shopId, description,
                before, after, access.ipAddress()));
    }
}
