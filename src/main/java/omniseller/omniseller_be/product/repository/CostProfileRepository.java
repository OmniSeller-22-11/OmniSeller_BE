package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.CostProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CostProfileRepository extends JpaRepository<CostProfile, UUID> {
}
