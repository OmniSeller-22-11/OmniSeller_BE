package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.AiExchange;
import omniseller.omniseller_be.ai.dto.gateway.AiCompletion;
import omniseller.omniseller_be.ai.dto.gateway.AiPrompt;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.exception.AiProviderException.Reason;
import omniseller.omniseller_be.ai.service.AiCompletionParser;
import omniseller.omniseller_be.ai.service.AiExchangeRecorder;
import omniseller.omniseller_be.ai.service.AiProviderService;
import omniseller.omniseller_be.ai.support.StreamingCompletionReader;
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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Service
public class AiProviderServiceImpl implements AiProviderService {

    private static final Logger log = LoggerFactory.getLogger(AiProviderServiceImpl.class);

    private static final String OLLAMA = "ollama";
    private static final String OPENAI = "openai";
    private static final String RULES = "rules";
    private static final String API_PATH = "/v1";
    private static final String CHAT_COMPLETIONS_PATH = "/chat/completions";
    private static final String SCHEMA_NAME = "operations_answer";
    private static final String SCHEMA_LOCATION = "ai/answer.schema.json";
    private static final int LOG_SNIPPET_LENGTH = 300;
    private static final BigDecimal TOKENS_PER_MILLION = BigDecimal.valueOf(1_000_000);
    private static final int COST_SCALE = 6;

    private final String provider;
    private final AiProperties.ProviderSettings settings;
    private final ObjectMapper objectMapper;
    private final AiCompletionParser completionParser;
    private final AiExchangeRecorder exchangeRecorder;
    private final RestClient restClient;
    private final Map<String, Object> responseFormat;

    public AiProviderServiceImpl(AiProperties properties,
                                 ObjectMapper objectMapper,
                                 AiCompletionParser completionParser,
                                 AiExchangeRecorder exchangeRecorder) {
        this.provider = properties.provider() == null ? RULES : properties.provider().toLowerCase();
        this.settings = resolveSettings(properties);
        this.objectMapper = objectMapper;
        this.completionParser = completionParser;
        this.exchangeRecorder = exchangeRecorder;
        this.restClient = settings == null ? null : buildRestClient(settings);
        this.responseFormat = buildResponseFormat(loadSchema(objectMapper));
    }

    @Override
    public boolean isConfigured() {
        return settings != null;
    }

    @Override
    public String providerName() {
        return settings == null ? RULES : provider;
    }

    @Override
    public String modelName() {
        return settings == null ? RULES : settings.model();
    }

    @Override
    public AiCompletion complete(AiPrompt prompt, Object recordedInput, Consumer<String> contentListener) {
        if (settings == null) {
            throw new IllegalStateException("AI provider is not configured");
        }
        boolean streaming = contentListener != null;
        String requestJson = writeJson(buildRequestBody(prompt, streaming));
        long startedAt = System.nanoTime();
        ProviderResponse response;
        try {
            response = restClient.post()
                .uri(CHAT_COMPLETIONS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestJson.getBytes(StandardCharsets.UTF_8))
                .exchangeForRequiredValue((request, clientResponse) -> {
                    int status = clientResponse.getStatusCode().value();
                    if (status >= 400 || !streaming) {
                        String body = new String(clientResponse.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        return new ProviderResponse(status, body, null, elapsedMillis(startedAt));
                    }
                    StringBuilder raw = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(clientResponse.getBody(), StandardCharsets.UTF_8))) {
                        AiCompletion completion = StreamingCompletionReader.read(
                            reader, objectMapper, contentListener, raw, startedAt);
                        return new ProviderResponse(status, raw.toString(), completion, elapsedMillis(startedAt));
                    }
                });
        } catch (AiProviderException e) {
            record(prompt, recordedInput, requestJson, 0, null, elapsedMillis(startedAt));
            throw failure(prompt, e);
        } catch (RestClientException e) {
            record(prompt, recordedInput, requestJson, 0, null, elapsedMillis(startedAt));
            throw failure(prompt, new AiProviderException(Reason.TRANSPORT, e.getMessage()));
        }
        record(prompt, recordedInput, requestJson, response.status(), response.body(), response.latencyMs());
        if (response.status() >= 400) {
            throw failure(prompt, new AiProviderException(Reason.HTTP_ERROR,
                "HTTP " + response.status() + ": " + snippet(response.body())));
        }
        try {
            AiCompletion completion = resolveCompletion(response);
            completionParser.requireUsable(completion);
            logSuccess(prompt, completion);
            return completion;
        } catch (AiProviderException e) {
            throw failure(prompt, e);
        }
    }

    @Override
    public AiUsage usage(AiCompletion completion) {
        BigDecimal cost = BigDecimal.ZERO;
        if (settings != null) {
            cost = price(settings.inputUsdPerMillion(), completion.promptTokens())
                .add(price(settings.outputUsdPerMillion(), completion.completionTokens()))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
        }
        return new AiUsage(completion.promptTokens(), completion.completionTokens(), completion.reasoningTokens(),
            completion.latencyMs(), cost);
    }

    private AiCompletion resolveCompletion(ProviderResponse response) {
        AiCompletion streamed = response.completion();
        if (streamed == null) {
            return completionParser.readEnvelope(response.body(), response.latencyMs());
        }
        boolean emptyStream = streamed.finishReason() == null && streamed.content().isEmpty();
        if (emptyStream && response.body() != null && response.body().strip().startsWith("{")) {
            return completionParser.readEnvelope(response.body(), response.latencyMs());
        }
        return streamed;
    }

    private AiProviderException failure(AiPrompt prompt, AiProviderException exception) {
        log.warn("AI call failed provider={} model={} template={} reason={} detail={}",
            provider, settings.model(), prompt.template(), exception.getReason(), exception.getDetail());
        return exception;
    }

    private void record(AiPrompt prompt, Object input, String requestJson, int status, String body, long latencyMs) {
        exchangeRecorder.record(new AiExchange(
            provider, settings.model(), prompt.template(), input, requestJson, status, body, latencyMs));
    }

    private Map<String, Object> buildRequestBody(AiPrompt prompt, boolean streaming) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", settings.model());
        body.put("messages", List.of(message("system", prompt.system()), message("user", prompt.user())));
        body.put("response_format", responseFormat);
        body.put(settings.tokenLimitParam(), prompt.maxOutputTokens() != null
            ? Math.min(prompt.maxOutputTokens(), settings.maxOutputTokens())
            : settings.maxOutputTokens());
        if (StringUtils.hasText(settings.reasoningEffort())) {
            body.put("reasoning_effort", settings.reasoningEffort());
        }
        if (settings.temperature() != null) {
            body.put("temperature", settings.temperature());
        }
        if (streaming) {
            body.put("stream", true);
            body.put("stream_options", Map.of("include_usage", true));
        }
        return body;
    }

    private void logSuccess(AiPrompt prompt, AiCompletion completion) {
        log.info("AI call ok provider={} model={} template={} latencyMs={} promptTokens={} completionTokens={} reasoningTokens={}",
            provider, settings.model(), prompt.template(), completion.latencyMs(), completion.promptTokens(),
            completion.completionTokens(), completion.reasoningTokens());
    }

    private String writeJson(Map<String, Object> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize AI request", e);
        }
    }

    private static BigDecimal price(BigDecimal usdPerMillion, int tokens) {
        if (usdPerMillion == null || tokens <= 0) {
            return BigDecimal.ZERO;
        }
        return usdPerMillion.multiply(BigDecimal.valueOf(tokens)).divide(TOKENS_PER_MILLION, COST_SCALE + 2,
            RoundingMode.HALF_UP);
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

    private static Map<String, String> message(String role, String content) {
        Map<String, String> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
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

    private record ProviderResponse(int status, String body, AiCompletion completion, long latencyMs) {
    }
}
