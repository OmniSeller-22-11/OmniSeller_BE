package omniseller.omniseller_be.promotion.repository;

import omniseller.omniseller_be.promotion.entity.PromotionProduct;
import omniseller.omniseller_be.promotion.entity.PromotionProductId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromotionProductRepository extends JpaRepository<PromotionProduct, PromotionProductId> {
}
