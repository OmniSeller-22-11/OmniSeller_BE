package omniseller.omniseller_be.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.config.AiConfig;
import omniseller.omniseller_be.ai.config.AiGuardrails;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.dto.context.AiRuleHit;
import omniseller.omniseller_be.ai.service.AiAnswerCache;
import omniseller.omniseller_be.ai.service.implement.AiAnswerValidatorImpl;
import omniseller.omniseller_be.ai.service.implement.AiCompletionParserImpl;
import omniseller.omniseller_be.ai.service.implement.AiExchangeRecorderImpl;
import omniseller.omniseller_be.ai.service.implement.AiFallbackAnswerFactoryImpl;
import omniseller.omniseller_be.ai.service.implement.AiGatewayServiceImpl;
import omniseller.omniseller_be.ai.service.implement.AiPromptBuilderImpl;
import omniseller.omniseller_be.ai.service.implement.AiProviderServiceImpl;
import omniseller.omniseller_be.common.service.ContentRuleScanner;
import omniseller.omniseller_be.content.config.ContentRuleConfig;
import omniseller.omniseller_be.content.service.implement.ContentRuleScannerImpl;
import omniseller.omniseller_be.order.config.ReportProperties;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class AiTestFixtures {

    public static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    public static final AiGuardrails GUARDRAILS = AiConfig.loadGuardrails(OBJECT_MAPPER);
    public static final ContentRuleScanner SCANNER = new ContentRuleScannerImpl(ContentRuleConfig.load(OBJECT_MAPPER));
    public static final ReportProperties REPORT = new ReportProperties("Asia/Ho_Chi_Minh", 14, 30, 90, 5, 6,
        new BigDecimal("3"), new BigDecimal("40"), new BigDecimal("20"), new BigDecimal("50"), new BigDecimal("80"));

    private AiTestFixtures() {
    }

    public static AiProperties properties(String provider, String openaiKey, String baseUrl, boolean recording,
                                          String recordingDirectory) {
        return new AiProperties(
            provider,
            new AiProperties.ProviderSettings(baseUrl, null, "qwen3:1.7b", "none", 0.0, "max_tokens", 1200, 5,
                BigDecimal.ZERO, BigDecimal.ZERO),
            new AiProperties.ProviderSettings(baseUrl, openaiKey, "gpt-6-luna", "low", null, "max_completion_tokens",
                4000, 5, new BigDecimal("0.10"), new BigDecimal("0.50")),
            new AiProperties.Recording(recording, recordingDirectory),
            new AiProperties.Cache(true, 24),
            new AiProperties.Stream(60_000),
            new AiProperties.Context(BigDecimal.TEN, 30, 14, 20));
    }

    public static AiProviderServiceImpl provider(AiProperties properties) {
        return new AiProviderServiceImpl(properties, OBJECT_MAPPER, new AiCompletionParserImpl(OBJECT_MAPPER),
            new AiExchangeRecorderImpl(properties, OBJECT_MAPPER));
    }

    public static AiGatewayServiceImpl gateway(AiProviderServiceImpl provider, AiAnswerCache cache) {
        return new AiGatewayServiceImpl(provider, new AiPromptBuilderImpl(OBJECT_MAPPER, SCANNER),
            new AiCompletionParserImpl(OBJECT_MAPPER), new AiAnswerValidatorImpl(GUARDRAILS, SCANNER),
            new AiFallbackAnswerFactoryImpl(GUARDRAILS), cache, OBJECT_MAPPER);
    }

    public static AiContext context(String template, String selected, List<AiFact> facts) {
        List<AiRuleHit> hits = SCANNER.scan(selected, "shopee").stream()
            .map(hit -> new AiRuleHit(hit.code(), hit.matched(), hit.severity(), hit.scope(), hit.source(),
                hit.replacement()))
            .toList();
        return new AiContext(template, null, null, selected, "Ổn chưa?", new LinkedHashMap<>(), facts, hits, List.of(),
            List.of("selected_text", "product.price"), "medium", List.of());
    }

    public static AiFact fact(String key, String value, String unit) {
        return new AiFact(key, key, new BigDecimal(value), unit, "profit_calculator");
    }

    public static String answerJson(Map<String, Object> overrides) {
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("verdict", "ok");
        answer.put("headline", "Nội dung phù hợp quy định");
        answer.put("reasons", List.of(Map.of("text", "Không có cụm từ bị cấm.", "evidence_ref", "selected_text")));
        answer.put("metrics", List.of());
        answer.put("suggestions", List.of());
        answer.put("confidence", "medium");
        answer.put("rule_refs", List.of());
        answer.put("follow_ups", List.of("Bạn muốn tối ưu tiêu đề không?"));
        answer.putAll(overrides);
        try {
            return OBJECT_MAPPER.writeValueAsString(answer);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static final class MemoryCache implements AiAnswerCache {

        private final Map<String, AiAnswer> entries = new LinkedHashMap<>();
        private final List<String> writes = new ArrayList<>();

        @Override
        public Optional<AiAnswer> get(String key) {
            return Optional.ofNullable(entries.get(key));
        }

        @Override
        public void put(String key, AiAnswer answer) {
            entries.put(key, answer);
            writes.add(key);
        }

        public List<String> writes() {
            return writes;
        }
    }

    public static final class NoCache implements AiAnswerCache {

        @Override
        public Optional<AiAnswer> get(String key) {
            return Optional.empty();
        }

        @Override
        public void put(String key, AiAnswer answer) {
        }
    }
}
