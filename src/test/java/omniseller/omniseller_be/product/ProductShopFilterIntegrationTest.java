package omniseller.omniseller_be.product;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductShopFilterIntegrationTest extends TestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shopFilterAndSkuSearchRunOnPostgres() throws Exception {
        AuthResult auth = registerAndLogin("filter-" + UUID.randomUUID() + "@test.com", "Test1234!", "Filter", "Filter");
        UUID workspaceId = UUID.fromString(auth.workspaceId());
        UUID shopA = shop(workspaceId, "shopee", "A");
        UUID shopB = shop(workspaceId, "tiktok_shop", "B");
        UUID onA = product(workspaceId, "ONLY-A", "Áo chỉ bán Shopee");
        UUID onB = product(workspaceId, "ONLY-B", "Quần chỉ bán TikTok");
        product(workspaceId, "DRAFT-1", "Nháp chưa đăng");
        listing(onA, shopA);
        listing(onB, shopB);

        assertEquals(List.of("ONLY-A"), skus(auth, "?shopId=" + shopA));
        assertEquals(List.of("ONLY-B"), skus(auth, "?search=only-b"));
        assertEquals(3, skus(auth, "").size());
    }

    private List<String> skus(AuthResult auth, String query) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/products" + query)
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode content = objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("content");
        List<String> skus = new ArrayList<>();
        content.forEach(item -> skus.add(item.path("sku").asText()));
        skus.sort(String::compareTo);
        return skus;
    }

    private UUID shop(UUID workspaceId, String channel, String name) {
        return jdbcTemplate.queryForObject("""
            INSERT INTO shop (workspace_id, channel, shop_name, external_shop_id, connection_status, product_count)
            VALUES (?, ?, ?, ?, 'connected', 0) RETURNING id
            """, UUID.class, workspaceId, channel, name, name + System.nanoTime());
    }

    private UUID product(UUID workspaceId, String sku, String name) {
        return jdbcTemplate.queryForObject("""
            INSERT INTO product (workspace_id, sku, name, images, tags, price, stock, stock_status, status, created_at, updated_at)
            VALUES (?, ?, ?, '[]', '[]', 100000, 5, 'safe', 'active', now(), now()) RETURNING id
            """, UUID.class, workspaceId, sku, name);
    }

    private void listing(UUID productId, UUID shopId) {
        jdbcTemplate.update("INSERT INTO product_listing (product_id, shop_id) VALUES (?, ?)", productId, shopId);
    }
}
