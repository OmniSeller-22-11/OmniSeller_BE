package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import omniseller.omniseller_be.ai.service.AiProviderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class AiProviderServiceImpl implements AiProviderService {

    private static final Logger log = LoggerFactory.getLogger(AiProviderServiceImpl.class);

    private static final String SYSTEM_PROMPT = """
        Bạn là chuyên gia kiểm tra nội dung sản phẩm bán trên sàn thương mại điện tử Việt Nam (Shopee, TikTok Shop).

        Nhiệm vụ: phân tích đoạn văn bản mà người dùng bôi đen và trả lời câu hỏi của họ.

        Quy tắc kiểm tra:
        - Từ ngữ cấm: "chính hãng 100%", "giá rẻ nhất", "tốt nhất thị trường", "chữa bệnh", "trị dứt điểm", "cam kết hiệu quả", và các từ khẳng định tuyệt đối tương tự.
        - Tiêu đề ≤ 120 ký tự, không viết hoa toàn bộ, không nhồi từ khoá.
        - Mô tả nên có từ khoá SEO tự nhiên, không spam.
        - Giá phải hợp lý so với giá vốn (lãi tối thiểu 5%).

        Trả lời CHÍNH XÁC theo format JSON (không markdown, không giải thích thêm):
        {
          "verdict": "ok" hoặc "needs_improvement" hoặc "risky",
          "riskLevel": "low" hoặc "medium" hoặc "high",
          "reason": "Lý do ngắn gọn, 1-2 câu tiếng Việt",
          "suggestion": "Đoạn viết lại gợi ý (null nếu verdict là ok)"
        }""";

    private static final List<String> BANNED_WORDS = List.of(
        "chính hãng 100%", "giá rẻ nhất", "tốt nhất thị trường",
        "chữa bệnh", "trị dứt điểm", "cam kết hiệu quả",
        "vĩnh viễn không đối thủ", "đỉnh cao", "triệt để"
    );

    @Value("${app.ai.provider:ollama}")
    private String provider;

    @Value("${app.ai.ollama.base-url:http://localhost:11434}")
    private String ollamaBaseUrl;

    @Value("${app.ai.ollama.model:qwen2.5:3b}")
    private String ollamaModel;

    @Value("${app.ai.openai.base-url:https://api.openai.com}")
    private String openaiBaseUrl;

    @Value("${app.ai.openai.api-key:}")
    private String openaiApiKey;

    @Value("${app.ai.openai.model:gpt-4o-mini}")
    private String openaiModel;

    @Value("${app.ai.max-tokens:500}")
    private int maxTokens;

    @Value("${app.ai.timeout-seconds:30}")
    private int timeoutSeconds;

    private final ObjectMapper objectMapper;

    public AiProviderServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public ChatGptAnalysisResult analyzeContent(String selectedText, String userQuestion,
                                                 String channelName, String productName) {
        boolean useOllama = "ollama".equalsIgnoreCase(provider);
        boolean useOpenai = "openai".equalsIgnoreCase(provider);

        if (useOpenai && (openaiApiKey == null || openaiApiKey.isBlank())) {
            log.info("OpenAI API key not configured, using rule-based fallback");
            return fallbackRuleBased(selectedText);
        }

        if (!useOllama && !useOpenai) {
            log.info("Unknown AI provider '{}', using rule-based fallback", provider);
            return fallbackRuleBased(selectedText);
        }

        String baseUrl = useOllama ? ollamaBaseUrl + "/v1" : openaiBaseUrl + "/v1";
        String model = useOllama ? ollamaModel : openaiModel;

        String userPrompt = "Kênh: %s. Sản phẩm: %s.\nĐoạn bôi đen: \"%s\"\nCâu hỏi: %s"
            .formatted(
                channelName != null ? channelName : "Không rõ",
                productName != null ? productName : "Không rõ",
                selectedText,
                userQuestion
            );

        Map<String, Object> requestBody = Map.of(
            "model", model,
            "max_tokens", maxTokens,
            "temperature", 0.3,
            "messages", List.of(
                Map.of("role", "system", "content", SYSTEM_PROMPT),
                Map.of("role", "user", "content", userPrompt)
            )
        );

        try {
            RestClient.Builder builder = RestClient.builder()
                .baseUrl(baseUrl);

            RestClient client = builder.build();

            RestClient.RequestBodySpec request = client.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON);

            if (useOpenai) {
                request = request.header("Authorization", "Bearer " + openaiApiKey);
            }

            String responseJson = request
                .body(requestBody)
                .retrieve()
                .body(String.class);

            JsonNode root = objectMapper.readTree(responseJson);
            String content = root.path("choices").get(0).path("message").path("content").asText();

            String cleanContent = content.strip();
            if (cleanContent.startsWith("```")) {
                cleanContent = cleanContent.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "");
            }

            return objectMapper.readValue(cleanContent, ChatGptAnalysisResult.class);
        } catch (Exception e) {
            log.error("{} API call failed: {}", useOllama ? "Ollama" : "OpenAI", e.getMessage());
            throw new RuntimeException("AI response invalid", e);
        }
    }

    private ChatGptAnalysisResult fallbackRuleBased(String selectedText) {
        String lower = selectedText.toLowerCase();
        for (String banned : BANNED_WORDS) {
            if (lower.contains(banned.toLowerCase())) {
                return new ChatGptAnalysisResult(
                    "risky",
                    "high",
                    "Phát hiện từ ngữ vi phạm quy định sàn: \"" + banned + "\". Cần thay thế bằng từ ngữ trung lập hơn.",
                    selectedText.replace(banned, "[cần sửa]")
                );
            }
        }

        if (selectedText.length() > 120 && !selectedText.contains("\n")) {
            return new ChatGptAnalysisResult(
                "needs_improvement",
                "medium",
                "Tiêu đề vượt quá 120 ký tự. Nên rút gọn để tối ưu hiển thị trên sàn.",
                null
            );
        }

        return new ChatGptAnalysisResult(
            "ok",
            "low",
            "Nội dung phù hợp với quy định các sàn thương mại điện tử.",
            null
        );
    }
}
