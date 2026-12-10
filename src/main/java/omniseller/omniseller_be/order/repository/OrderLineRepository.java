package omniseller.omniseller_be.order.repository;

import omniseller.omniseller_be.order.entity.OrderLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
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

    @Query(value = """
        SELECT DATE(h.ordered_at AT TIME ZONE CAST(:zone AS text)) AS d,
               h.shop_id,
               pl.product_id,
               MAX(COALESCE(p.sku, pl.external_sku)),
               MAX(COALESCE(p.name, l.product_name)),
               MAX(p.cost_of_goods),
               MAX(cp.shipping_cost),
               CAST(SUM(l.quantity) AS BIGINT),
               CAST(SUM(l.quantity * l.unit_price) AS BIGINT),
               CAST(COUNT(DISTINCT h.id) AS BIGINT)
          FROM order_line l
          JOIN order_header h ON h.id = l.order_id
          LEFT JOIN product_listing pl ON pl.id = l.product_listing_id
          LEFT JOIN product p ON p.id = pl.product_id
          LEFT JOIN cost_profile cp ON cp.product_id = pl.product_id AND cp.shop_id = h.shop_id
         WHERE h.shop_id = ANY(:shopIds)
           AND h.ordered_at >= :startInclusive
           AND h.ordered_at <  :endExclusive
           AND h.status <> 'cancelled'
         GROUP BY d, h.shop_id, pl.product_id, CASE WHEN pl.product_id IS NULL THEN l.product_name END
        """, nativeQuery = true)
    List<Object[]> aggregateDailyLines(@Param("shopIds") UUID[] shopIds,
                                       @Param("startInclusive") Instant startInclusive,
                                       @Param("endExclusive") Instant endExclusive,
                                       @Param("zone") String zone);
}
