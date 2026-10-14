package omniseller.omniseller_be.audit.service.implement;

import omniseller.omniseller_be.audit.dto.response.AuditLogResponse;
import omniseller.omniseller_be.audit.entity.AuditLog;
import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.audit.repository.AuditLogRepository;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.common.dto.PageResponse;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;
    private final MembershipRepository membershipRepository;

    public AuditServiceImpl(AuditLogRepository auditLogRepository,
                            MembershipRepository membershipRepository) {
        this.auditLogRepository = auditLogRepository;
        this.membershipRepository = membershipRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getActivityLog(UUID workspaceId, String membershipId,
                                                          String actionType, LocalDate from, LocalDate to,
                                                          String keyword, int page, int size) {
        List<AuditLog> allLogs = auditLogRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);

        List<AuditLog> filtered = allLogs.stream()
            .filter(log -> membershipId == null || membershipId.isEmpty()
                || log.getMembershipId().toString().equals(membershipId))
            .filter(log -> actionType == null || actionType.isEmpty()
                || log.getActionType().name().equalsIgnoreCase(actionType))
            .filter(log -> from == null
                || !log.getCreatedAt().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate().isBefore(from))
            .filter(log -> to == null
                || !log.getCreatedAt().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate().isAfter(to))
            .filter(log -> keyword == null || keyword.isEmpty()
                || log.getDescription().toLowerCase().contains(keyword.toLowerCase()))
            .toList();

        int totalItems = filtered.size();
        int totalPages = (int) Math.ceil((double) totalItems / size);
        int startIdx = page * size;
        int endIdx = Math.min(startIdx + size, totalItems);

        List<AuditLog> paged = startIdx < totalItems ? filtered.subList(startIdx, endIdx) : List.of();

        List<AuditLogResponse> items = paged.stream().map(this::toResponse).toList();
        return new PageResponse<>(items, page, size, totalItems, totalPages);
    }

    @Override
    @Transactional
    public void logAction(UUID workspaceId, UUID membershipId, ActionType type,
                          UUID shopId, String description, Map<String, Object> before,
                          Map<String, Object> after, String ipAddress) {
        AuditLog log = new AuditLog();
        log.setWorkspaceId(workspaceId);
        log.setMembershipId(membershipId);
        log.setActionType(type);
        log.setShopId(shopId);
        log.setDescription(description);
        log.setBeforeValue(before);
        log.setAfterValue(after);
        log.setIpAddress(ipAddress);
        log.setCreatedAt(Instant.now());
        auditLogRepository.save(log);
    }

    private AuditLogResponse toResponse(AuditLog log) {
        String memberName = null;
        String memberRole = null;

        Membership membership = membershipRepository.findById(log.getMembershipId()).orElse(null);
        if (membership != null) {
            memberName = membership.getUser().getName();
            memberRole = membership.getRole().name().toLowerCase();
        }

        return new AuditLogResponse(
            log.getId(),
            log.getActionType().name().toLowerCase(),
            log.getDescription(),
            log.getMembershipId(),
            memberName,
            memberRole,
            log.getShopId(),
            log.getBeforeValue(),
            log.getAfterValue(),
            log.getIpAddress(),
            log.getCreatedAt()
        );
    }
}
