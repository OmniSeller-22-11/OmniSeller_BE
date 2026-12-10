package omniseller.omniseller_be.billing.repository;

import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByWorkspaceId(UUID workspaceId);

    @Query("SELECT s FROM Subscription s JOIN FETCH s.plan WHERE s.workspace.id = :workspaceId")
    Optional<Subscription> findByWorkspaceIdWithPlan(@Param("workspaceId") UUID workspaceId);

    @Query("""
        SELECT s FROM Subscription s JOIN FETCH s.plan LEFT JOIN FETCH s.pendingPlan
        WHERE (s.status IN :running AND s.currentPeriodEnd <= :today)
           OR (s.status = :grace AND (s.graceUntil IS NULL OR s.graceUntil <= :today))
           OR s.status IN :ended
        """)
    List<Subscription> findDueForLifecycle(@Param("today") LocalDate today,
                                           @Param("running") Collection<SubscriptionStatus> running,
                                           @Param("grace") SubscriptionStatus grace,
                                           @Param("ended") Collection<SubscriptionStatus> ended);

    @Modifying
    @Query(value = """
        UPDATE subscription s
        SET ai_used_count = CASE WHEN s.ai_quota_reset_date <= CURRENT_DATE THEN 1 ELSE s.ai_used_count + 1 END,
            ai_quota_reset_date = CASE WHEN s.ai_quota_reset_date <= CURRENT_DATE
                THEN CAST(s.ai_quota_reset_date + make_interval(months => CAST(
                    EXTRACT(YEAR FROM age(CURRENT_DATE, s.ai_quota_reset_date)) * 12
                    + EXTRACT(MONTH FROM age(CURRENT_DATE, s.ai_quota_reset_date)) + 1 AS integer)) AS date)
                ELSE s.ai_quota_reset_date END
        FROM plan p
        WHERE p.id = s.plan_id
          AND s.workspace_id = :workspaceId
          AND p.ai_quota_monthly > 0
          AND (s.ai_quota_reset_date <= CURRENT_DATE OR s.ai_used_count < p.ai_quota_monthly)
        """, nativeQuery = true)
    int consumeAiQuota(@Param("workspaceId") UUID workspaceId);

    @Modifying
    @Query(value = """
        UPDATE subscription
        SET ai_used_count = ai_used_count - 1
        WHERE workspace_id = :workspaceId AND ai_used_count > 0
        """, nativeQuery = true)
    int refundAiQuota(@Param("workspaceId") UUID workspaceId);
}
