package omniseller.omniseller_be.billing.repository;

import omniseller.omniseller_be.billing.entity.Plan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlanRepository extends JpaRepository<Plan, Short> {

    Optional<Plan> findByCode(String code);
}
