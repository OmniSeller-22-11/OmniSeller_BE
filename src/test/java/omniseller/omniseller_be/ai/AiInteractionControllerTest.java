package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.ai.service.AiProviderService;
import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AiInteractionControllerTest extends TestBase {

    @MockitoBean
    private AiProviderService aiProviderService;

    private AuthResult auth;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("ai-test@test.com", "Test1234!", "AI User", "AI Shop");
    }

    @Test
    void askAi_normalText_returns200() throws Exception {
        when(aiProviderService.analyzeContent(any(), any(), any(), any()))
            .thenReturn(new ChatGptAnalysisResult("ok", "low",
                "Nội dung phù hợp với quy định.", null));

        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"selectedText":"Bình giữ nhiệt inox 304","userQuestion":"Đoạn này đúng quy định chưa?","contextLabel":"Test"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.verdict").value("ok"));
    }

    @Test
    void askAi_bannedWord_returnsRisky() throws Exception {
        when(aiProviderService.analyzeContent(any(), any(), any(), any()))
            .thenReturn(new ChatGptAnalysisResult("risky", "high",
                "Phát hiện từ vi phạm: triệt để", "Nên thay thế bằng từ khác"));

        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"selectedText":"Giữ nhiệt triệt để 24h","userQuestion":"Kiểm tra từ cấm","contextLabel":"Test"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.verdict").value("risky"));
    }

    @Test
    void askAi_aiFailure_returns500() throws Exception {
        when(aiProviderService.analyzeContent(any(), any(), any(), any()))
            .thenThrow(new RuntimeException("AI response invalid"));

        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"selectedText":"Test text","userQuestion":"Test question","contextLabel":"Test"}
                    """))
            .andExpect(status().is5xxServerError());
    }

    @Test
    void askAi_providerUnavailable_returns503AndRefundsQuota() throws Exception {
        when(aiProviderService.analyzeContent(any(), any(), any(), any()))
            .thenThrow(new AiProviderException(AiProviderException.Reason.TRANSPORT, "connection refused"));
        int usedBefore = aiUsedCount();

        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"selectedText":"Test text","userQuestion":"Test question","contextLabel":"Test"}
                    """))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("Chưa kiểm tra được lúc này, vui lòng thử lại sau"));

        assertEquals(usedBefore, aiUsedCount());
    }

    @Test
    void getHistory_returns200_paginated() throws Exception {
        when(aiProviderService.analyzeContent(any(), any(), any(), any()))
            .thenReturn(new ChatGptAnalysisResult("ok", "low", "OK", null));

        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"selectedText":"Test for history","userQuestion":"Test?","contextLabel":"Test"}
                    """))
            .andExpect(status().isOk());

        // Get memberships to find membership ID
        var membersResult = mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/members")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andReturn();
        var membersJson = objectMapper.readTree(membersResult.getResponse().getContentAsString());
        String membershipId = membersJson.path("data").get(0).path("id").asText();

        mockMvc.perform(get("/api/memberships/" + membershipId + "/ai/history")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    void updateAction_applied_returns200() throws Exception {
        when(aiProviderService.analyzeContent(any(), any(), any(), any()))
            .thenReturn(new ChatGptAnalysisResult("ok", "low", "OK", "Suggestion text"));

        var askResult = mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"selectedText":"Action test","userQuestion":"Test?","contextLabel":"Test"}
                    """))
            .andExpect(status().isOk())
            .andReturn();

        var askJson = objectMapper.readTree(askResult.getResponse().getContentAsString());
        String interactionId = askJson.path("data").path("id").asText();

        mockMvc.perform(patch("/api/ai/interactions/" + interactionId + "/action")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"action":"applied"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.userAction").value("applied"));
    }

    private int aiUsedCount() throws Exception {
        var result = mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/subscription")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("aiUsedCount").asInt();
    }
}
