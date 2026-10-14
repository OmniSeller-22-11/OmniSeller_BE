package omniseller.omniseller_be.audit.repository;

import omniseller.omniseller_be.audit.entity.AuditLog;
import omniseller.omniseller_be.audit.entity.AuditLogId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, AuditLogId> {

    List<AuditLog> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    @Query("SELECT a FROM AuditLog a WHERE a.workspaceId = :workspaceId " +
           "AND (:membershipId IS NULL OR a.membershipId = :membershipId) " +
           "AND (:actionType IS NULL OR a.actionType = :actionType) " +
           "AND (:fromDate IS NULL OR a.createdAt >= :fromDate) " +
           "AND (:toDate IS NULL OR a.createdAt <= :toDate) " +
           "ORDER BY a.createdAt DESC")
    Page<AuditLog> findFiltered(
        @Param("workspaceId") UUID workspaceId,
        @Param("membershipId") UUID membershipId,
        @Param("actionType") omniseller.omniseller_be.audit.enums.ActionType actionType,
        @Param("fromDate") Instant fromDate,
        @Param("toDate") Instant toDate,
        Pageable pageable
    );
}
