package omniseller.omniseller_be.ai.repository;

import omniseller.omniseller_be.ai.entity.AiSystemUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface AiSystemUsageRepository extends JpaRepository<AiSystemUsage, Long> {

    @Query(nativeQuery = true, value = """
        SELECT day, SUM(cost), SUM(requests), SUM(cached), SUM(fallbacks), SUM(tokens), SUM(background)
        FROM (
            SELECT CAST(timezone(:zone, created_at) AS DATE) AS day, COALESCE(cost_usd, 0) AS cost, 1 AS requests,
                   CASE WHEN cached THEN 1 ELSE 0 END AS cached, CASE WHEN fallback THEN 1 ELSE 0 END AS fallbacks,
                   COALESCE(prompt_tokens, 0) + COALESCE(completion_tokens, 0) AS tokens, 0 AS background
            FROM ai_interaction WHERE created_at >= :from
            UNION ALL
            SELECT CAST(timezone(:zone, created_at) AS DATE), cost_usd, 0, 0, 0, prompt_tokens + completion_tokens, 1
            FROM ai_system_usage WHERE created_at >= :from
        ) usage
        GROUP BY day
        ORDER BY day
        """)
    List<Object[]> dailyCosts(@Param("from") Instant from, @Param("zone") String zone);

    @Query(nativeQuery = true, value = """
        SELECT w.id, w.name, SUM(u.cost), SUM(u.requests), SUM(u.background)
        FROM (
            SELECT m.workspace_id AS workspace_id, COALESCE(a.cost_usd, 0) AS cost, 1 AS requests, 0 AS background
            FROM ai_interaction a JOIN membership m ON m.id = a.membership_id
            WHERE a.created_at >= :from
            UNION ALL
            SELECT s.workspace_id, s.cost_usd, 0, 1 FROM ai_system_usage s WHERE s.created_at >= :from
        ) u
        JOIN workspace w ON w.id = u.workspace_id
        GROUP BY w.id, w.name
        ORDER BY SUM(u.cost) DESC, SUM(u.requests) DESC
        LIMIT :limit
        """)
    List<Object[]> topWorkspaces(@Param("from") Instant from, @Param("limit") int limit);

    @Query(nativeQuery = true, value = """
        SELECT percentile_cont(0.95) WITHIN GROUP (ORDER BY latency_ms)
        FROM ai_interaction
        WHERE created_at >= :from AND cached = false AND fallback = false AND latency_ms IS NOT NULL
        """)
    Double latencyP95(@Param("from") Instant from);

    @Query(nativeQuery = true, value = """
        SELECT COALESCE((SELECT SUM(cost_usd) FROM ai_interaction WHERE created_at >= :from), 0)
             + COALESCE((SELECT SUM(cost_usd) FROM ai_system_usage WHERE created_at >= :from), 0)
        """)
    BigDecimal spentSince(@Param("from") Instant from);

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
        INSERT INTO ai_cost_alert (kind, period_key, spent_usd, sent_at)
        VALUES (:kind, :period, :spent, :at)
        ON CONFLICT DO NOTHING
        """)
    int claimAlert(@Param("kind") String kind, @Param("period") String period, @Param("spent") BigDecimal spent,
                   @Param("at") Instant at);
}
