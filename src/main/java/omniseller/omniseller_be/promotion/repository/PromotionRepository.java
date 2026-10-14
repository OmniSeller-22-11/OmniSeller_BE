package omniseller.omniseller_be.promotion.repository;

import omniseller.omniseller_be.promotion.entity.Promotion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PromotionRepository extends JpaRepository<Promotion, UUID> {
}
