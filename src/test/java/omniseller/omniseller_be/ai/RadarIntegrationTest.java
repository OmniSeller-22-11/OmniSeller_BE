package omniseller.omniseller_be.ai;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.ai.service.RadarService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RadarIntegrationTest extends TestBase {

    @Autowired
    private RadarService radarService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void brokenShopBecomesOneRankedCardThatResolvesWhenFixed() throws Exception {
        AuthResult auth = registerAndLogin("radar-" + UUID.randomUUID() + "@test.com", "Test1234!", "Radar User", "Radar");
        UUID workspaceId = UUID.fromString(auth.workspaceId());
        UUID shopId = shop(auth);
        jdbcTemplate.update("UPDATE shop SET connection_status = 'needs_reconnect' WHERE id = ?", shopId);

        assertEquals(1, radarService.scan(workspaceId));
        assertEquals(0, radarService.scan(workspaceId));

        JsonNode cards = reminders(auth);
        assertEquals(1, cards.size());
        JsonNode card = cards.get(0);
        assertEquals("shop_sync", card.path("reminderType").asText());
        assertEquals("shop:" + shopId, card.path("targetKey").asText());
        assertEquals("/stores", card.path("actionPath").asText());
        assertEquals(1, card.path("signals").size());

        mockMvc.perform(patch("/api/ai/reminders/" + card.path("id").asText() + "/snooze")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"days\":3}"))
            .andExpect(status().isOk());
        assertEquals(0, reminders(auth).size());

        jdbcTemplate.update("UPDATE shop SET connection_status = 'connected' WHERE id = ?", shopId);
        radarService.scan(workspaceId);
        assertEquals("resolved", jdbcTemplate.queryForObject(
            "SELECT status FROM ai_reminder WHERE workspace_id = ? AND target_key = ?", String.class, workspaceId,
            "shop:" + shopId));

        jdbcTemplate.update("UPDATE shop SET connection_status = 'needs_reconnect' WHERE id = ?", shopId);
        mockMvc.perform(post("/api/workspaces/" + workspaceId + "/ai/reminders/scan")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk());
        assertEquals(1, reminders(auth).size());
        assertEquals(2, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM ai_reminder WHERE workspace_id = ? AND target_key = ?", Integer.class, workspaceId,
            "shop:" + shopId));
    }

    private UUID shop(AuthResult auth) throws Exception {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("channel", "shopee");
        body.put("shopName", "Shopee Radar");
        body.put("externalShopId", "RADAR-" + System.nanoTime());
        MvcResult created = mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/shops")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asText());
    }

    private JsonNode reminders(AuthResult auth) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/ai/reminders")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }
}
