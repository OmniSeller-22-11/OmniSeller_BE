package omniseller.omniseller_be.order.repository;

import omniseller.omniseller_be.order.entity.OrderHeader;
import omniseller.omniseller_be.order.entity.OrderHeaderId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OrderHeaderRepository extends JpaRepository<OrderHeader, OrderHeaderId> {

    List<OrderHeader> findByShopIdAndOrderedAtBetween(UUID shopId, Instant start, Instant end);

    Page<OrderHeader> findByShopIdIn(List<UUID> shopIds, Pageable pageable);

    @Query(value = """
        SELECT DATE(ordered_at AT TIME ZONE 'Asia/Ho_Chi_Minh') AS d,
               COALESCE(SUM(total_amount), 0)   AS gmv,
               COUNT(*)                          AS orders
          FROM order_header
         WHERE shop_id = ANY(:shopIds)
           AND ordered_at >= :startInclusive
           AND ordered_at <  :endExclusive
         GROUP BY d
         ORDER BY d
        """, nativeQuery = true)
    List<Object[]> aggregateDailyByShopIds(
        @org.springframework.data.repository.query.Param("shopIds") UUID[] shopIds,
        @org.springframework.data.repository.query.Param("startInclusive") Instant startInclusive,
        @org.springframework.data.repository.query.Param("endExclusive") Instant endExclusive
    );

    @Query(value = """
        SELECT CAST(COUNT(*) AS BIGINT),
               CAST(COALESCE(SUM(total_amount) FILTER (WHERE status <> 'cancelled'), 0) AS BIGINT),
               CAST(COUNT(*) FILTER (WHERE status = 'completed') AS BIGINT),
               CAST(COUNT(*) FILTER (WHERE status = 'cancelled') AS BIGINT),
               CAST(EXTRACT(EPOCH FROM MIN(ordered_at)) AS BIGINT)
          FROM order_header
         WHERE shop_id = :shopId
           AND ordered_at >= :since
        """, nativeQuery = true)
    List<Object[]> aggregateShopStats(
        @org.springframework.data.repository.query.Param("shopId") UUID shopId,
        @org.springframework.data.repository.query.Param("since") Instant since
    );

    @Query(value = """
        SELECT DATE(ordered_at AT TIME ZONE CAST(:zone AS text)) AS d,
               shop_id,
               CAST(COUNT(*) FILTER (WHERE status <> 'cancelled') AS BIGINT),
               CAST(COALESCE(SUM(total_amount) FILTER (WHERE status <> 'cancelled'), 0) AS BIGINT),
               CAST(COUNT(*) FILTER (WHERE status = 'cancelled') AS BIGINT),
               CAST(COALESCE(SUM(total_amount) FILTER (WHERE status = 'cancelled'), 0) AS BIGINT)
          FROM order_header
         WHERE shop_id = ANY(:shopIds)
           AND ordered_at >= :startInclusive
           AND ordered_at <  :endExclusive
         GROUP BY d, shop_id
         ORDER BY d
        """, nativeQuery = true)
    List<Object[]> aggregateDailyByShop(
        @org.springframework.data.repository.query.Param("shopIds") UUID[] shopIds,
        @org.springframework.data.repository.query.Param("startInclusive") Instant startInclusive,
        @org.springframework.data.repository.query.Param("endExclusive") Instant endExclusive,
        @org.springframework.data.repository.query.Param("zone") String zone
    );
}
