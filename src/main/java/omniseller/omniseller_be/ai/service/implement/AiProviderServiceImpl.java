package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.AiExchange;
import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.exception.AiProviderException.Reason;
import omniseller.omniseller_be.ai.service.AiCompletionParser;
import omniseller.omniseller_be.ai.service.AiExchangeRecorder;
import omniseller.omniseller_be.ai.service.AiProviderService;
import omniseller.omniseller_be.ai.service.AiResponseValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AiProviderServiceImpl implements AiProviderService {

    private static final Logger log = LoggerFactory.getLogger(AiProviderServiceImpl.class);

    private static final String OLLAMA = "ollama";
    private static final String OPENAI = "openai";
    private static final String API_PATH = "/v1";
    private static final String CHAT_COMPLETIONS_PATH = "/chat/completions";
    private static final String SCHEMA_NAME = "content_analysis";
    private static final String SCHEMA_LOCATION = "ai/content-analysis.schema.json";
    private static final String VERDICT_OK = "ok";
    private static final String UNKNOWN = "Không rõ";
    private static final String MASK = "[cần sửa]";
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int LOG_SNIPPET_LENGTH = 300;

    private static final String SYSTEM_PROMPT_TEMPLATE = """
        Bạn là chuyên gia kiểm tra nội dung sản phẩm bán trên sàn thương mại điện tử Việt Nam (Shopee, TikTok Shop).

        Nhiệm vụ: phân tích đoạn văn bản mà người dùng bôi đen và trả lời câu hỏi của họ.

        Quy tắc kiểm tra:
        - Từ ngữ cấm: %s, và các từ khẳng định tuyệt đối tương tự.
        - Tiêu đề ≤ 120 ký tự, không viết hoa toàn bộ, không nhồi từ khoá.
        - Mô tả nên có từ khoá SEO tự nhiên, không spam.
        - Giá phải hợp lý so với giá vốn (lãi tối thiểu 5%%).

        Trả lời CHÍNH XÁC theo format JSON (không markdown, không giải thích thêm):
        {
          "verdict": "ok" hoặc "needs_improvement" hoặc "risky",
          "riskLevel": "low" hoặc "medium" hoặc "high",
          "reason": "Lý do ngắn gọn, 1-2 câu tiếng Việt",
          "suggestion": "Đoạn viết lại gợi ý (null nếu verdict là ok)"
        }""";

    private static final String USER_PROMPT_TEMPLATE = "Kênh: %s. Sản phẩm: %s.\nĐoạn bôi đen: \"%s\"\nCâu hỏi: %s";

    private final String provider;
    private final AiProperties.ProviderSettings settings;
    private final ObjectMapper objectMapper;
    private final AiCompletionParser completionParser;
    private final AiResponseValidator responseValidator;
    private final AiExchangeRecorder exchangeRecorder;
    private final RestClient restClient;
    private final String systemPrompt;
    private final Map<String, Object> responseFormat;

    public AiProviderServiceImpl(AiProperties properties,
                                 ObjectMapper objectMapper,
                                 AiCompletionParser completionParser,
                                 AiResponseValidator responseValidator,
                                 AiExchangeRecorder exchangeRecorder) {
        this.provider = properties.provider();
        this.settings = resolveSettings(properties);
        this.objectMapper = objectMapper;
        this.completionParser = completionParser;
        this.responseValidator = responseValidator;
        this.exchangeRecorder = exchangeRecorder;
        this.restClient = settings == null ? null : buildRestClient(settings);
        this.systemPrompt = SYSTEM_PROMPT_TEMPLATE.formatted(quoted(responseValidator.bannedPhrases()));
        this.responseFormat = buildResponseFormat(loadSchema(objectMapper));
    }

    @Override
    public ChatGptAnalysisResult analyzeContent(String selectedText, String userQuestion,
                                                 String channelName, String productName) {
        if (settings == null) {
            log.info("AI provider '{}' is not configured, using rule-based fallback", provider);
            return fallbackRuleBased(selectedText);
        }

        Map<String, String> input = describeInput(selectedText, userQuestion, channelName, productName);
        String requestJson = writeJson(buildRequestBody(input));
        try {
            ProviderResponse response = send(input, requestJson);
            ChatGptAnalysisResult result = completionParser.parseCompletion(response.body(), ChatGptAnalysisResult.class);
            List<String> violations = responseValidator.validateAnalysis(result);
            if (!violations.isEmpty()) {
                throw new AiProviderException(Reason.CONTRACT_VIOLATION, String.join("; ", violations));
            }
            logSuccess(response);
            return applyRuleOverride(result, selectedText);
        } catch (AiProviderException e) {
            log.warn("AI call failed provider={} model={} reason={} detail={}",
                provider, settings.model(), e.getReason(), e.getDetail());
            throw e;
        }
    }

    private ProviderResponse send(Map<String, String> input, String requestJson) {
        long startedAt = System.nanoTime();
        ProviderResponse response;
        try {
            response = restClient.post()
                .uri(CHAT_COMPLETIONS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestJson.getBytes(StandardCharsets.UTF_8))
                .exchangeForRequiredValue((request, clientResponse) -> new ProviderResponse(
                    clientResponse.getStatusCode().value(),
                    new String(clientResponse.getBody().readAllBytes(), StandardCharsets.UTF_8),
                    elapsedMillis(startedAt)));
        } catch (RestClientException e) {
            record(input, requestJson, 0, null, elapsedMillis(startedAt));
            throw new AiProviderException(Reason.TRANSPORT, e.getMessage());
        }
        record(input, requestJson, response.status(), response.body(), response.latencyMs());
        if (response.status() >= 400) {
            throw new AiProviderException(Reason.HTTP_ERROR,
                "HTTP " + response.status() + ": " + snippet(response.body()));
        }
        return response;
    }

    private void record(Map<String, String> input, String requestJson, int status, String body, long latencyMs) {
        exchangeRecorder.record(new AiExchange(
            provider, settings.model(), SCHEMA_NAME, input, requestJson, status, body, latencyMs));
    }

    private Map<String, Object> buildRequestBody(Map<String, String> input) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", settings.model());
        body.put("messages", List.of(message("system", systemPrompt), message("user", userPrompt(input))));
        body.put("response_format", responseFormat);
        body.put(settings.tokenLimitParam(), settings.maxOutputTokens());
        if (StringUtils.hasText(settings.reasoningEffort())) {
            body.put("reasoning_effort", settings.reasoningEffort());
        }
        if (settings.temperature() != null) {
            body.put("temperature", settings.temperature());
        }
        return body;
    }

    private ChatGptAnalysisResult applyRuleOverride(ChatGptAnalysisResult result, String selectedText) {
        if (!VERDICT_OK.equals(result.verdict())) {
            return result;
        }
        Optional<String> banned = responseValidator.findBannedPhrase(selectedText);
        if (banned.isEmpty()) {
            return result;
        }
        log.warn("AI verdict ok overridden by banned phrase '{}' provider={} model={}",
            banned.get(), provider, settings.model());
        return bannedPhraseResult(selectedText, banned.get());
    }

    private ChatGptAnalysisResult fallbackRuleBased(String selectedText) {
        Optional<String> banned = responseValidator.findBannedPhrase(selectedText);
        if (banned.isPresent()) {
            return bannedPhraseResult(selectedText, banned.get());
        }

        if (selectedText.length() > TITLE_MAX_LENGTH && !selectedText.contains("\n")) {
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

    private ChatGptAnalysisResult bannedPhraseResult(String selectedText, String phrase) {
        return new ChatGptAnalysisResult(
            "risky",
            "high",
            "Phát hiện từ ngữ vi phạm quy định sàn: \"" + phrase + "\". Cần thay thế bằng từ ngữ trung lập hơn.",
            maskPhrase(selectedText, phrase)
        );
    }

    private void logSuccess(ProviderResponse response) {
        JsonNode usage = readTreeQuietly(response.body()).path("usage");
        log.info("AI call ok provider={} model={} latencyMs={} promptTokens={} completionTokens={} reasoningTokens={}",
            provider, settings.model(), response.latencyMs(),
            usage.path("prompt_tokens").asInt(0),
            usage.path("completion_tokens").asInt(0),
            usage.path("completion_tokens_details").path("reasoning_tokens").asInt(0));
    }

    private JsonNode readTreeQuietly(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            return objectMapper.missingNode();
        }
    }

    private String writeJson(Map<String, Object> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize AI request", e);
        }
    }

    private static AiProperties.ProviderSettings resolveSettings(AiProperties properties) {
        if (OLLAMA.equalsIgnoreCase(properties.provider())) {
            return properties.ollama();
        }
        if (OPENAI.equalsIgnoreCase(properties.provider())
            && properties.openai() != null
            && StringUtils.hasText(properties.openai().apiKey())) {
            return properties.openai();
        }
        return null;
    }

    private static RestClient buildRestClient(AiProperties.ProviderSettings settings) {
        Duration timeout = Duration.ofSeconds(settings.timeoutSeconds());
        HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(timeout)
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        RestClient.Builder builder = RestClient.builder()
            .baseUrl(settings.baseUrl() + API_PATH)
            .requestFactory(requestFactory);
        if (StringUtils.hasText(settings.apiKey())) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + settings.apiKey());
        }
        return builder.build();
    }

    private static Map<String, Object> loadSchema(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(SCHEMA_LOCATION).getInputStream()) {
            return objectMapper.readValue(input, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load AI response schema " + SCHEMA_LOCATION, e);
        }
    }

    private static Map<String, Object> buildResponseFormat(Map<String, Object> schema) {
        Map<String, Object> jsonSchema = new LinkedHashMap<>();
        jsonSchema.put("name", SCHEMA_NAME);
        jsonSchema.put("strict", true);
        jsonSchema.put("schema", schema);
        Map<String, Object> format = new LinkedHashMap<>();
        format.put("type", "json_schema");
        format.put("json_schema", jsonSchema);
        return format;
    }

    private static Map<String, String> describeInput(String selectedText, String userQuestion,
                                                     String channelName, String productName) {
        Map<String, String> input = new LinkedHashMap<>();
        input.put("selectedText", selectedText);
        input.put("userQuestion", userQuestion);
        input.put("channelName", channelName);
        input.put("productName", productName);
        return input;
    }

    private static String userPrompt(Map<String, String> input) {
        return USER_PROMPT_TEMPLATE.formatted(
            orUnknown(input.get("channelName")),
            orUnknown(input.get("productName")),
            input.get("selectedText"),
            input.get("userQuestion"));
    }

    private static Map<String, String> message(String role, String content) {
        Map<String, String> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private static String quoted(List<String> phrases) {
        return phrases.stream().map(phrase -> "\"" + phrase + "\"").collect(Collectors.joining(", "));
    }

    private static String maskPhrase(String text, String phrase) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC);
        return Pattern.compile(Pattern.quote(phrase), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
            .matcher(normalized)
            .replaceAll(Matcher.quoteReplacement(MASK));
    }

    private static String orUnknown(String value) {
        return value != null ? value : UNKNOWN;
    }

    private static String snippet(String body) {
        if (body == null) {
            return "";
        }
        return body.length() <= LOG_SNIPPET_LENGTH ? body : body.substring(0, LOG_SNIPPET_LENGTH);
    }

    private static long elapsedMillis(long startedAt) {
        return Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
    }

    private record ProviderResponse(int status, String body, long latencyMs) {
    }
}
