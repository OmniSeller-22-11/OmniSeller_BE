package omniseller.omniseller_be.site;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SiteContentControllerTest extends TestBase {

    private static final String ADMIN_EMAIL = "site-admin@2211.test";
    private static final String SELLER_EMAIL = "site-seller@2211.test";
    private static final String PASSWORD = "Password123!";
    private static final byte[] PNG_HEADER = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01, 0x02};

    private String adminToken() throws Exception {
        return registerAndLogin(ADMIN_EMAIL, PASSWORD, "Site Admin", "22.11 Admin").accessToken();
    }

    private String sellerToken() throws Exception {
        return registerAndLogin(SELLER_EMAIL, PASSWORD, "Site Seller", "Shop Seller").accessToken();
    }

    private ResultActions saveDraft(String token, Map<String, Object> content) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", content);
        return mockMvc.perform(put("/api/site/admin/draft")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions publish(String token, String note) throws Exception {
        return mockMvc.perform(post("/api/site/admin/publish")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(Map.of("note", note))));
    }

    private static Map<String, Object> contentWithMarker(String marker) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("version", 1);
        content.put("marker", marker);
        content.put("slots", Map.of("hero.subtitle", Map.of("text", "Nội dung " + marker)));
        return content;
    }

    @Test
    void login_marksOnlyConfiguredEmailsAsPlatformAdmin() throws Exception {
        adminToken();
        sellerToken();
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", PASSWORD))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.user.platformAdmin").value(true));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", SELLER_EMAIL, "password", PASSWORD))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.user.platformAdmin").value(false));
    }

    @Test
    void publishedContent_isPublicAndCacheable() throws Exception {
        mockMvc.perform(get("/api/site/content"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(header().string("Cache-Control", containsString("max-age")));
    }

    @Test
    void anonymousUser_cannotEditDraft() throws Exception {
        mockMvc.perform(get("/api/site/admin/draft")).andExpect(status().isUnauthorized());
    }

    @Test
    void seller_cannotReadEditOrUpload() throws Exception {
        String token = sellerToken();
        mockMvc.perform(get("/api/site/admin/draft").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
        saveDraft(token, contentWithMarker("seller")).andExpect(status().isForbidden());
        publish(token, "seller").andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/site/admin/assets")
                .file(new MockMultipartFile("file", "a.png", "image/png", PNG_HEADER))
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
    }

    @Test
    void admin_savesDraftThenPublishes() throws Exception {
        String token = adminToken();
        saveDraft(token, contentWithMarker("publish-flow"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.content.marker").value("publish-flow"));

        mockMvc.perform(get("/api/site/admin/draft").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.content.marker").value("publish-flow"));

        publish(token, "Chiến dịch Tết")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.publishedAt").isNotEmpty());

        mockMvc.perform(get("/api/site/content"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.content.marker").value("publish-flow"))
            .andExpect(jsonPath("$.data.content.slots['hero.subtitle'].text").value("Nội dung publish-flow"));

        mockMvc.perform(get("/api/site/admin/revisions").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].note").value("Chiến dịch Tết"))
            .andExpect(jsonPath("$.data[0].status").value("published"))
            .andExpect(jsonPath("$.data[0].publishedByName").value("Site Admin"));
    }

    @Test
    void restore_copiesPublishedRevisionIntoDraft() throws Exception {
        String token = adminToken();
        saveDraft(token, contentWithMarker("restore-a")).andExpect(status().isOk());
        publish(token, "Bản A").andExpect(status().isOk());
        saveDraft(token, contentWithMarker("restore-b")).andExpect(status().isOk());

        MvcResult revisions = mockMvc.perform(get("/api/site/admin/revisions").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode latest = objectMapper.readTree(revisions.getResponse().getContentAsString()).path("data").get(0);

        mockMvc.perform(post("/api/site/admin/revisions/" + latest.path("id").asText() + "/restore")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.content.marker").value("restore-a"));

        mockMvc.perform(get("/api/site/content"))
            .andExpect(jsonPath("$.data.content.marker").value("restore-a"));
    }

    @Test
    void oversizedDraft_isRejected() throws Exception {
        String token = adminToken();
        char[] filler = new char[300_000];
        Arrays.fill(filler, 'a');
        Map<String, Object> content = contentWithMarker("too-big");
        content.put("filler", new String(filler));
        saveDraft(token, content).andExpect(status().isBadRequest());
    }

    @Test
    void uploadedImage_isServedPublicly() throws Exception {
        String token = adminToken();
        MvcResult upload = mockMvc.perform(multipart("/api/site/admin/assets")
                .file(new MockMultipartFile("file", "banner.png", "image/png", PNG_HEADER))
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.contentType").value("image/png"))
            .andReturn();
        String url = objectMapper.readTree(upload.getResponse().getContentAsString()).path("data").path("url").asText();

        mockMvc.perform(get("/api" + url))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "image/png"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("Cache-Control", containsString("immutable")));
    }

    @Test
    void uploadDisguisedAsImage_isRejected() throws Exception {
        String token = adminToken();
        mockMvc.perform(multipart("/api/site/admin/assets")
                .file(new MockMultipartFile("file", "x.png", "image/png", "<html><script>alert(1)</script>".getBytes()))
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest());
    }

    @Test
    void uploadOverLimit_isRejected() throws Exception {
        String token = adminToken();
        byte[] large = new byte[2 * 1024 * 1024 + 1];
        System.arraycopy(PNG_HEADER, 0, large, 0, PNG_HEADER.length);
        mockMvc.perform(multipart("/api/site/admin/assets")
                .file(new MockMultipartFile("file", "large.png", "image/png", large))
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest());
    }
}
