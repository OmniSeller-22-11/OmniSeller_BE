package omniseller.omniseller_be.promotion.repository;

import omniseller.omniseller_be.promotion.entity.Promotion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PromotionRepository extends JpaRepository<Promotion, UUID> {

    List<Promotion> findByWorkspaceId(UUID workspaceId);
}
