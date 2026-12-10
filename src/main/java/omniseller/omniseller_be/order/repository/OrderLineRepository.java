package omniseller.omniseller_be.order.repository;

import omniseller.omniseller_be.order.entity.OrderLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OrderLineRepository extends JpaRepository<OrderLine, UUID> {

    @Query(value = """
        SELECT h.external_order_id, h.ordered_at, h.status, h.shop_id, l.quantity, l.unit_price
          FROM order_line l
          JOIN product_listing pl ON pl.id = l.product_listing_id
          JOIN order_header h ON h.id = l.order_id
         WHERE pl.product_id = :productId
           AND h.shop_id = ANY(:shopIds)
         ORDER BY h.ordered_at DESC
         LIMIT :limit
        """, nativeQuery = true)
    List<Object[]> findRecentLinesForProduct(@Param("productId") UUID productId, @Param("shopIds") UUID[] shopIds,
                                             @Param("limit") int limit);
}
