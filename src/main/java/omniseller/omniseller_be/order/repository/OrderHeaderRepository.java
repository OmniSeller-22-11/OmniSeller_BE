package omniseller.omniseller_be.order.repository;

import omniseller.omniseller_be.order.entity.OrderHeader;
import omniseller.omniseller_be.order.entity.OrderHeaderId;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OrderHeaderRepository extends JpaRepository<OrderHeader, OrderHeaderId> {

    List<OrderHeader> findByShopIdAndOrderedAtBetween(UUID shopId, Instant start, Instant end);

    Page<OrderHeader> findByShopIdIn(List<UUID> shopIds, Pageable pageable);
}
