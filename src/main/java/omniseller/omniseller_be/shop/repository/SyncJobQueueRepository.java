package omniseller.omniseller_be.shop.repository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class SyncJobQueueRepository {

    private static final String CLAIM_NEXT_DUE = """
        UPDATE sync_job
        SET status = 'running', started_at = now(), heartbeat_at = now(), attempts = attempts + 1
        WHERE id = (
            SELECT candidate.id
            FROM sync_job candidate
            WHERE candidate.status IN ('queued', 'retrying')
              AND candidate.next_run_at <= now()
              AND NOT EXISTS (
                  SELECT 1 FROM sync_job active
                  WHERE active.shop_id = candidate.shop_id AND active.status = 'running'
              )
            ORDER BY candidate.next_run_at, candidate.id
            LIMIT 1
            FOR UPDATE SKIP LOCKED
        )
        RETURNING id
        """;

    private final JdbcTemplate jdbcTemplate;

    public SyncJobQueueRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<Long> claimNextDue() {
        try {
            List<Long> ids = jdbcTemplate.queryForList(CLAIM_NEXT_DUE, Long.class);
            return ids.stream().findFirst();
        } catch (DuplicateKeyException ex) {
            return Optional.empty();
        }
    }
}
