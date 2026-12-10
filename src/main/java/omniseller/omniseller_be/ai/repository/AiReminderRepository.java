package omniseller.omniseller_be.ai.repository;

import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.enums.ReminderType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiReminderRepository extends JpaRepository<AiReminder, UUID> {

    List<AiReminder> findByWorkspaceIdAndStatusOrderBySeverityAscCreatedAtDesc(UUID workspaceId, ReminderStatus status);

    boolean existsByIdAndWorkspaceId(UUID id, UUID workspaceId);

    List<AiReminder> findByWorkspaceIdAndTargetKeyIsNotNullAndClearedAtIsNull(UUID workspaceId);

    @Query("""
        SELECT r FROM AiReminder r
        WHERE r.workspace.id = :workspaceId AND r.status = :status
        ORDER BY r.score DESC NULLS LAST, r.createdAt DESC
        """)
    List<AiReminder> findRanked(@Param("workspaceId") UUID workspaceId, @Param("status") ReminderStatus status);

    @Query("""
        SELECT r FROM AiReminder r LEFT JOIN FETCH r.targetProduct
        WHERE r.workspace.id = :workspaceId AND r.status = :status
        ORDER BY r.score DESC NULLS LAST, r.createdAt DESC
        """)
    List<AiReminder> findRankedWithProduct(@Param("workspaceId") UUID workspaceId,
                                           @Param("status") ReminderStatus status);

    @Query("SELECT r FROM AiReminder r LEFT JOIN FETCH r.targetProduct WHERE r.id = :id AND r.workspace.id = :workspaceId")
    Optional<AiReminder> findWithProduct(@Param("id") UUID id, @Param("workspaceId") UUID workspaceId);

    @Transactional
    @Modifying
    @Query("UPDATE AiReminder r SET r.preparedUntil = :until WHERE r.id = :id")
    int markPrepared(@Param("id") UUID id, @Param("until") Instant until);

    @Query(value = "SELECT pg_try_advisory_xact_lock(hashtext(:key))", nativeQuery = true)
    boolean tryScanLock(@Param("key") String key);

    boolean existsByWorkspaceIdAndTargetProductIdAndReminderTypeAndStatus(
        UUID workspaceId, UUID targetProductId, ReminderType reminderType, ReminderStatus status);

    boolean existsByWorkspaceIdAndReminderTypeAndStatus(
        UUID workspaceId, ReminderType reminderType, ReminderStatus status);
}
