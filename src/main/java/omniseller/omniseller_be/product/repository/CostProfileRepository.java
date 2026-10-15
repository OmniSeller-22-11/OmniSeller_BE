package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.CostProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CostProfileRepository extends JpaRepository<CostProfile, UUID> {

    List<CostProfile> findByProductWorkspaceId(UUID workspaceId);

    List<CostProfile> findByProductId(UUID productId);

    Optional<CostProfile> findByProductIdAndShopId(UUID productId, UUID shopId);
}
