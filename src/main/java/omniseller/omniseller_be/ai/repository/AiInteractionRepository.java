package omniseller.omniseller_be.ai.repository;

import omniseller.omniseller_be.ai.entity.AiInteraction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AiInteractionRepository extends JpaRepository<AiInteraction, UUID> {

    List<AiInteraction> findByMembershipIdOrderByCreatedAtDesc(UUID membershipId);
}
