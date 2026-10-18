package omniseller.omniseller_be.billing.repository;

import omniseller.omniseller_be.billing.entity.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByWorkspaceId(UUID workspaceId);

    @Query("SELECT s FROM Subscription s JOIN FETCH s.plan WHERE s.workspace.id = :workspaceId")
    Optional<Subscription> findByWorkspaceIdWithPlan(@Param("workspaceId") UUID workspaceId);
}
