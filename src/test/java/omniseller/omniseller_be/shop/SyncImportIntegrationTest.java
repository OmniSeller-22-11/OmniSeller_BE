package omniseller.omniseller_be.shop;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.shop.service.SyncEngineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SyncImportIntegrationTest extends TestBase {

    private static final String PRODUCTS_CSV = String.join("\n",
        "SKU,Tên sản phẩm,Giá,Kho hàng,Mã sản phẩm",
        "SYNC-AO-L,Áo thun sync,150000,12,9001",
        "SYNC-QUAN,Quần sync,250000,0,9002");

    private static final String ORDERS_CSV = String.join("\n",
        "Mã đơn hàng,Ngày đặt hàng,Trạng Thái Đơn Hàng,SKU phân loại hàng,Tên sản phẩm,Giá ưu đãi,Số lượng",
        "SYNC-0001,2026-12-01 10:22,Hoàn thành,SYNC-AO-L,Áo thun sync,150000,2",
        "SYNC-0001,2026-12-01 10:22,Hoàn thành,SYNC-QUAN,Quần sync,250000,1",
        "SYNC-0002,2026-12-02 09:00,Đã hủy,SYNC-AO-L,Áo thun sync,150000,1",
        "SYNC-0003,ngày sai,Hoàn thành,SYNC-AO-L,Áo thun sync,150000,1");

    @Autowired
    private SyncEngineService syncEngineService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private AuthResult auth;
    private String shopPath;
    private UUID shopId;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("sync-" + UUID.randomUUID() + "@test.com", "Test1234!", "Sync User", "Sync Import");
        Map<String, String> body = new LinkedHashMap<>();
        body.put("channel", "shopee");
        body.put("shopName", "Shopee Sync");
        body.put("externalShopId", "SYNC-" + System.nanoTime());
        MvcResult created = mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/shops")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn();
        shopId = UUID.fromString(objectMapper.readTree(created.getResponse().getContentAsString())
            .path("data").path("id").asText());
        shopPath = "/api/workspaces/" + auth.workspaceId() + "/shops/" + shopId;
    }

    @Test
    void importsProductsThenOrdersIdempotentlyAndLinksListings() throws Exception {
        long productJob = upload("products", "products.csv", PRODUCTS_CSV);
        drainQueue();
        JsonNode products = job(productJob);
        assertEquals("completed", products.path("status").asText());
        assertEquals(2, products.path("processedItems").asInt());
        assertEquals(2, jdbcTemplate.queryForObject(
            "SELECT product_count FROM shop WHERE id = ?", Integer.class, shopId));

        long orderJob = upload("orders", "orders.csv", ORDERS_CSV);
        drainQueue();
        JsonNode orders = job(orderJob);
        assertEquals("completed", orders.path("status").asText());
        assertEquals(2, orders.path("processedItems").asInt());
        assertEquals(1, orders.path("failedItems").asInt());
        assertEquals(5, orders.path("errors").get(0).path("row").asInt());

        assertEquals(550_000L, jdbcTemplate.queryForObject(
            "SELECT total_amount FROM order_header WHERE shop_id = ? AND external_order_id = 'SYNC-0001'",
            Long.class, shopId));
        assertEquals("cancelled", jdbcTemplate.queryForObject(
            "SELECT status FROM order_header WHERE shop_id = ? AND external_order_id = 'SYNC-0002'",
            String.class, shopId));
        Integer linkedLines = jdbcTemplate.queryForObject("""
            SELECT count(*) FROM order_line line
            JOIN order_header header ON header.id = line.order_id
            WHERE header.shop_id = ? AND line.product_listing_id IS NOT NULL
            """, Integer.class, shopId);
        assertEquals(3, linkedLines);

        upload("orders", "orders-again.csv", ORDERS_CSV);
        drainQueue();
        assertEquals(2, jdbcTemplate.queryForObject(
            "SELECT count(*) FROM order_header WHERE shop_id = ?", Integer.class, shopId));
        assertEquals(3, jdbcTemplate.queryForObject("""
            SELECT count(*) FROM order_line line
            JOIN order_header header ON header.id = line.order_id
            WHERE header.shop_id = ?
            """, Integer.class, shopId));
        assertEquals(0, jdbcTemplate.queryForObject(
            "SELECT count(*) FROM sync_import_file file JOIN sync_job job ON job.id = file.job_id WHERE job.shop_id = ?",
            Integer.class, shopId));
    }

    @Test
    void rejectsFileWithoutRequiredColumns() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "orders.csv", "text/csv",
            "Mã đơn hàng,Số lượng\nA1,1\n".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart(shopPath + "/imports")
                .file(file)
                .param("reportType", "orders")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(containsString("Ngày đặt hàng")));
    }

    @Test
    void apiSyncWithoutPartnerConnectorFailsClearlyAndKeepsShopConnected() throws Exception {
        MvcResult requested = mockMvc.perform(post(shopPath + "/sync")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("queued"))
            .andReturn();
        long jobId = objectMapper.readTree(requested.getResponse().getContentAsString()).path("data").path("id").asLong();

        drainQueue();

        JsonNode job = job(jobId);
        assertEquals("failed", job.path("status").asText());
        assertTrue(job.path("errorMessage").asText().contains("Nhập file"));
        assertEquals("connected", jdbcTemplate.queryForObject(
            "SELECT connection_status FROM shop WHERE id = ?", String.class, shopId));
    }

    private long upload(String reportType, String filename, String content) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", filename, "text/csv",
            content.getBytes(StandardCharsets.UTF_8));
        MvcResult result = mockMvc.perform(multipart(shopPath + "/imports")
                .file(file)
                .param("reportType", reportType)
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("queued"))
            .andReturn();
        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
        assertNotNull(data.path("id"));
        return data.path("id").asLong();
    }

    private void drainQueue() {
        while (syncEngineService.runDueJobs() > 0) {
            Thread.onSpinWait();
        }
    }

    private JsonNode job(long jobId) throws Exception {
        MvcResult result = mockMvc.perform(get(shopPath + "/sync-jobs/" + jobId)
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }
}
