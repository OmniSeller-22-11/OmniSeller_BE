package omniseller.omniseller_be.billing;

import com.fasterxml.jackson.databind.node.ObjectNode;
import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.billing.service.PayosSigner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@TestPropertySource(properties = {
    "app.billing.payos.client-id=test-client",
    "app.billing.payos.api-key=test-key",
    "app.billing.payos.checksum-key=test-checksum"
})
class PaymentWebhookIntegrationTest extends TestBase {

    private static final int DELIVERIES = 20;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PayosSigner signer;

    @Test
    void repeatedWebhookDeliveriesActivateThePlanOnce() throws Exception {
        UUID workspaceId = UUID.fromString(registerAndLogin("webhook-race@test.com", "Test1234!", "Webhook User",
            "Webhook Shop").workspaceId());
        long orderCode = 990_001L;
        insertOrder(workspaceId, orderCode, "premium", 699_000);
        String body = objectMapper.writeValueAsString(payload(orderCode, 699_000));

        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(DELIVERIES)) {
            List<Future<Integer>> calls = IntStream.range(0, DELIVERIES)
                .mapToObj(i -> pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(post("/api/billing/payos/webhook")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                        .andReturn().getResponse().getStatus();
                }))
                .toList();
            start.countDown();
            for (Future<Integer> call : calls) {
                assertEquals(200, call.get(60, TimeUnit.SECONDS));
            }
        }

        assertEquals("paid", jdbcTemplate.queryForObject(
            "SELECT status FROM payment_order WHERE order_code = ?", String.class, orderCode));
        assertEquals("premium", jdbcTemplate.queryForObject(
            "SELECT p.code FROM subscription s JOIN plan p ON p.id = s.plan_id WHERE s.workspace_id = ?",
            String.class, workspaceId));
        assertEquals("active", jdbcTemplate.queryForObject(
            "SELECT status FROM subscription WHERE workspace_id = ?", String.class, workspaceId));
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM audit_log WHERE workspace_id = ? AND action_type = 'plan'", Integer.class,
            workspaceId));
    }

    @Test
    void forgedWebhookIsRejectedAndChangesNothing() throws Exception {
        UUID workspaceId = UUID.fromString(registerAndLogin("webhook-forged@test.com", "Test1234!", "Forged User",
            "Forged Shop").workspaceId());
        long orderCode = 990_002L;
        insertOrder(workspaceId, orderCode, "highclass", 1_499_000);
        ObjectNode payload = payload(orderCode, 1_499_000);
        payload.put("signature", "0".repeat(64));

        int status = mockMvc.perform(post("/api/billing/payos/webhook")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
            .andReturn().getResponse().getStatus();

        assertEquals(400, status);
        assertEquals("pending", jdbcTemplate.queryForObject(
            "SELECT status FROM payment_order WHERE order_code = ?", String.class, orderCode));
        assertEquals("trialing", jdbcTemplate.queryForObject(
            "SELECT status FROM subscription WHERE workspace_id = ?", String.class, workspaceId));
    }

    private ObjectNode payload(long orderCode, long amount) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("code", "00");
        payload.put("desc", "success");
        payload.put("success", true);
        ObjectNode data = payload.putObject("data");
        data.put("orderCode", orderCode);
        data.put("amount", amount);
        data.put("description", "TT" + orderCode);
        data.put("reference", "FT" + orderCode);
        data.put("code", "00");
        data.put("desc", "success");
        data.putNull("counterAccountName");
        payload.put("signature", signer.signData(data));
        return payload;
    }

    private void insertOrder(UUID workspaceId, long orderCode, String planCode, long amount) {
        UUID ownerMembership = jdbcTemplate.queryForObject(
            "SELECT id FROM membership WHERE workspace_id = ? AND role = 'owner'", UUID.class, workspaceId);
        jdbcTemplate.update("""
            INSERT INTO payment_order (workspace_id, plan_id, billing_cycle, amount, order_code, provider, status,
                                       created_by, expires_at)
            SELECT ?, id, 'monthly', ?, ?, 'payos', 'pending', ?, now() + interval '30 minutes'
              FROM plan WHERE code = ?
            """, workspaceId, amount, orderCode, ownerMembership, planCode);
    }
}
