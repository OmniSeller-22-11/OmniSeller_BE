package omniseller.omniseller_be.audit.controller;

import omniseller.omniseller_be.audit.dto.response.AuditLogResponse;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.dto.PageResponse;
import omniseller.omniseller_be.common.security.RequiresFeature;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequiresFeature("workspace")
@RequestMapping("/api/workspaces/{workspaceId}/audit-log")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public ApiResponse<PageResponse<AuditLogResponse>> getActivityLog(
            @PathVariable UUID workspaceId,
            @RequestParam(required = false) String membershipId,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(auditService.getActivityLog(workspaceId, membershipId, actionType,
            from, to, keyword, page, size));
    }
}
