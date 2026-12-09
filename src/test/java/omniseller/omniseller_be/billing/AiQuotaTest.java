package omniseller.omniseller_be.billing;

import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.common.exception.QuotaExceededException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiQuotaTest extends TestBase {

    private static final int CALLS = 50;
    private static final int REMAINING = 10;

    @Autowired
    private FeatureGateService featureGateService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void concurrentCallsNeverExceedTheQuota() throws Exception {
        UUID workspaceId = workspace("quota-race@test.com");
        int quota = quota(workspaceId);
        setUsage(workspaceId, quota - REMAINING, LocalDate.now().plusDays(10));

        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(CALLS)) {
            List<Future<Object>> calls = IntStream.range(0, CALLS)
                .mapToObj(i -> pool.submit(() -> {
                    start.await();
                    try {
                        featureGateService.consumeAiQuota(workspaceId);
                        accepted.incrementAndGet();
                    } catch (QuotaExceededException e) {
                        rejected.incrementAndGet();
                    }
                    return null;
                }))
                .toList();
            start.countDown();
            for (Future<Object> call : calls) {
                call.get(60, TimeUnit.SECONDS);
            }
        }

        assertEquals(REMAINING, accepted.get());
        assertEquals(CALLS - REMAINING, rejected.get());
        assertEquals(quota, usedCount(workspaceId));
    }

    @Test
    void exhaustedQuotaIsRejected() throws Exception {
        UUID workspaceId = workspace("quota-full@test.com");
        setUsage(workspaceId, quota(workspaceId), LocalDate.now().plusDays(10));

        assertThrows(QuotaExceededException.class, () -> featureGateService.consumeAiQuota(workspaceId));
        assertEquals(0, featureGateService.getRemainingAiQuota(workspaceId));
    }

    @Test
    void passedResetDateStartsANewPeriod() throws Exception {
        UUID workspaceId = workspace("quota-reset@test.com");
        int quota = quota(workspaceId);
        setUsage(workspaceId, quota, LocalDate.now().minusDays(1));

        assertEquals(quota, featureGateService.getRemainingAiQuota(workspaceId));
        featureGateService.consumeAiQuota(workspaceId);

        assertEquals(1, usedCount(workspaceId));
        assertTrue(resetDate(workspaceId).isAfter(LocalDate.now()));
    }

    @Test
    void refundNeverGoesBelowZero() throws Exception {
        UUID workspaceId = workspace("quota-refund@test.com");
        setUsage(workspaceId, 0, LocalDate.now().plusDays(10));

        featureGateService.refundAiQuota(workspaceId);

        assertEquals(0, usedCount(workspaceId));
    }

    private UUID workspace(String email) throws Exception {
        return UUID.fromString(registerAndLogin(email, "Test1234!", "Quota User", "Quota Shop").workspaceId());
    }

    private int quota(UUID workspaceId) {
        return jdbcTemplate.queryForObject(
            "SELECT p.ai_quota_monthly FROM subscription s JOIN plan p ON p.id = s.plan_id WHERE s.workspace_id = ?",
            Integer.class, workspaceId);
    }

    private void setUsage(UUID workspaceId, int used, LocalDate resetDate) {
        jdbcTemplate.update("UPDATE subscription SET ai_used_count = ?, ai_quota_reset_date = ? WHERE workspace_id = ?",
            used, resetDate, workspaceId);
    }

    private int usedCount(UUID workspaceId) {
        return jdbcTemplate.queryForObject(
            "SELECT ai_used_count FROM subscription WHERE workspace_id = ?", Integer.class, workspaceId);
    }

    private LocalDate resetDate(UUID workspaceId) {
        return jdbcTemplate.queryForObject(
            "SELECT ai_quota_reset_date FROM subscription WHERE workspace_id = ?", LocalDate.class, workspaceId);
    }
}
