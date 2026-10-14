package omniseller.omniseller_be.order.repository;

import omniseller.omniseller_be.order.entity.OrderLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderLineRepository extends JpaRepository<OrderLine, UUID> {
}
