package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.ai.dto.gateway.AiCompletion;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.service.AiAnswerCache;
import omniseller.omniseller_be.ai.service.AiProviderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AiInteractionControllerTest extends TestBase {

    private static final String OK_ANSWER = AiTestFixtures.answerJson(Map.of());

    @MockitoBean
    private AiProviderService aiProviderService;

    @MockitoBean
    private AiAnswerCache aiAnswerCache;

    private AuthResult auth;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("ai-" + UUID.randomUUID() + "@test.com", "Test1234!", "AI User", "AI Shop");
        when(aiProviderService.isConfigured()).thenReturn(true);
        when(aiProviderService.providerName()).thenReturn("openai");
        when(aiProviderService.modelName()).thenReturn("gpt-6-luna");
        when(aiProviderService.usage(any())).thenReturn(new AiUsage(800, 160, 0, 900, new BigDecimal("0.000160")));
    }

    @Test
    void askAi_validAnswer_returnsTheVerdictCard() throws Exception {
        givenModelAnswers(OK_ANSWER);

        ask("Bình giữ nhiệt inox 304")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.verdict").value("ok"))
            .andExpect(jsonPath("$.data.answer.headline").value("Nội dung phù hợp quy định"))
            .andExpect(jsonPath("$.data.answer.follow_ups[0]").value("Bạn muốn tối ưu tiêu đề không?"))
            .andExpect(jsonPath("$.data.template").value("content_check"))
            .andExpect(jsonPath("$.data.fallback").value(false))
            .andExpect(jsonPath("$.data.model").value("gpt-6-luna"));
    }

    @Test
    void askAi_bannedWordWithOkVerdict_isOverriddenByRules() throws Exception {
        givenModelAnswers(OK_ANSWER);

        ask("Giữ nhiệt triệt để 24h")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.verdict").value("risky"))
            .andExpect(jsonPath("$.data.answer.rule_refs[0]").value("banned.triet-de"))
            .andExpect(jsonPath("$.data.fallback").value(true));
    }

    @Test
    void askAi_invalidAnswerTwice_fallsBackAndReturnsTheQuota() throws Exception {
        givenModelAnswers(AiTestFixtures.answerJson(Map.of("headline", "Bán thêm 40 đơn mỗi ngày")));
        int usedBefore = aiUsedCount();

        ask("Bình giữ nhiệt inox 304")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.fallback").value(true));

        verify(aiProviderService, times(2)).complete(any(), any(), any());
        assertEquals(usedBefore, aiUsedCount());
    }

    @Test
    void askAi_unexpectedFailure_returns500() throws Exception {
        when(aiProviderService.complete(any(), any(), any())).thenThrow(new RuntimeException("boom"));

        ask("Test text").andExpect(status().is5xxServerError());
    }

    @Test
    void askAi_providerUnavailable_returns503AndRefundsQuota() throws Exception {
        when(aiProviderService.complete(any(), any(), any()))
            .thenThrow(new AiProviderException(AiProviderException.Reason.TRANSPORT, "connection refused"));
        int usedBefore = aiUsedCount();

        ask("Test text")
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("Chưa kiểm tra được lúc này, vui lòng thử lại sau"));

        assertEquals(usedBefore, aiUsedCount());
    }

    @Test
    void askAi_selectionLongerThanLimit_returns400() throws Exception {
        ask("x".repeat(4001)).andExpect(status().isBadRequest());
    }

    @Test
    void askAiStream_sendsHeadlineDeltasThenTheAnswer() throws Exception {
        when(aiProviderService.complete(any(), any(), any())).thenAnswer(invocation -> {
            Consumer<String> listener = invocation.getArgument(2);
            if (listener != null) {
                int middle = OK_ANSWER.indexOf("phù hợp");
                listener.accept(OK_ANSWER.substring(0, middle));
                listener.accept(OK_ANSWER.substring(middle));
            }
            return completion(OK_ANSWER);
        });

        MvcResult result = mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask/stream")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("Bình giữ nhiệt inox 304")))
            .andExpect(status().isOk())
            .andReturn();

        String stream = result.getResponse().getContentAsString();
        assertTrue(result.getResponse().getContentType().startsWith("text/event-stream"));
        assertTrue(stream.indexOf("event: headline") < stream.indexOf("event: answer"), stream);
        assertTrue(stream.contains("\"delta\":\"Nội dung \""), stream);
        assertTrue(stream.contains("\"verdict\":\"ok\""), stream);
    }

    @Test
    void askAiStream_failureIsSentAsAnErrorEvent() throws Exception {
        when(aiProviderService.complete(any(), any(), any()))
            .thenThrow(new AiProviderException(AiProviderException.Reason.HTTP_ERROR, "HTTP 500"));

        MvcResult result = mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask/stream")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("Bình giữ nhiệt inox 304")))
            .andExpect(status().isOk())
            .andReturn();

        String stream = result.getResponse().getContentAsString();
        assertTrue(stream.contains("event: error"), stream);
        assertTrue(stream.contains("\"status\":503"), stream);
    }

    @Test
    void getHistory_returns200_paginated() throws Exception {
        givenModelAnswers(OK_ANSWER);
        ask("Test for history").andExpect(status().isOk());

        var membersResult = mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/members")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andReturn();
        var membersJson = objectMapper.readTree(membersResult.getResponse().getContentAsString());
        String membershipId = membersJson.path("data").get(0).path("id").asText();

        mockMvc.perform(get("/api/memberships/" + membershipId + "/ai/history")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items").isArray())
            .andExpect(jsonPath("$.data.items[0].answer.headline").value("Nội dung phù hợp quy định"));
    }

    @Test
    void updateAction_dismissedWithReason_returns200() throws Exception {
        givenModelAnswers(OK_ANSWER);
        var askResult = ask("Action test").andExpect(status().isOk()).andReturn();
        String interactionId = objectMapper.readTree(askResult.getResponse().getContentAsString())
            .path("data").path("id").asText();

        mockMvc.perform(patch("/api/ai/interactions/" + interactionId + "/action")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"action":"dismissed","reason":"Không đúng ngữ cảnh"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.userAction").value("dismissed"))
            .andExpect(jsonPath("$.data.dismissReason").value("Không đúng ngữ cảnh"));

        mockMvc.perform(patch("/api/ai/interactions/" + interactionId + "/action")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"action":"exploded"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(containsString("action")));
    }

    private void givenModelAnswers(String content) {
        when(aiProviderService.complete(any(), any(), any())).thenReturn(completion(content));
    }

    private static AiCompletion completion(String content) {
        return new AiCompletion(content, "stop", "", 800, 160, 0, 900);
    }

    private org.springframework.test.web.servlet.ResultActions ask(String selected) throws Exception {
        return mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/ai/ask")
            .header("Authorization", "Bearer " + auth.accessToken())
            .contentType(MediaType.APPLICATION_JSON)
            .content(body(selected)));
    }

    private String body(String selected) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
            "selectedText", selected,
            "userQuestion", "Đoạn này đúng quy định chưa?",
            "contextLabel", "Test",
            "template", "content_check"));
    }

    private int aiUsedCount() throws Exception {
        var result = mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/subscription")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("aiUsedCount").asInt();
    }
}
