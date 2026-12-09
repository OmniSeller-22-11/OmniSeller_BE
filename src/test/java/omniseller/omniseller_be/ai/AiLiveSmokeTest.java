package omniseller.omniseller_be.ai;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.service.implement.AiGatewayServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@EnabledIfEnvironmentVariable(named = "AI_SMOKE", matches = "true")
class AiLiveSmokeTest {

    private static final String CASES = "ai-smoke/cases.json";

    @Test
    void liveModelAnswersTheSmokeCasesWithinTheContract() throws Exception {
        String provider = env("AI_SMOKE_PROVIDER", "openai");
        String openaiKey = env("OPENAI_API_KEY", "");
        assumeTrue("ollama".equals(provider) || !openaiKey.isBlank(), "OPENAI_API_KEY is required for the openai smoke run");
        AiProperties properties = new AiProperties(
            provider,
            new AiProperties.ProviderSettings(env("OLLAMA_BASE_URL", "http://localhost:11434"), null,
                env("OLLAMA_MODEL", "qwen3:1.7b"), "none", 0.0, "max_tokens", 1200, 300,
                BigDecimal.ZERO, BigDecimal.ZERO),
            new AiProperties.ProviderSettings("https://api.openai.com", openaiKey, env("OPENAI_MODEL", "gpt-6-luna"),
                env("OPENAI_REASONING_EFFORT", "low"), null, "max_completion_tokens", 4000, 120,
                new BigDecimal("0.10"), new BigDecimal("0.50")),
            new AiProperties.Recording(true, env("AI_RECORDING_DIR", "target/ai-recordings")),
            new AiProperties.Cache(false, 0),
            new AiProperties.Stream(400_000),
            new AiProperties.Context(BigDecimal.TEN, 30, 14, 20));
        AiGatewayServiceImpl gateway = AiTestFixtures.gateway(AiTestFixtures.provider(properties),
            new AiTestFixtures.NoCache());

        JsonNode cases;
        try (InputStream input = new ClassPathResource(CASES).getInputStream()) {
            cases = AiTestFixtures.OBJECT_MAPPER.readTree(input);
        }
        List<String> report = new ArrayList<>();
        int passed = 0;
        for (JsonNode testCase : cases) {
            String name = testCase.path("name").asText();
            AiContext context = AiTestFixtures.OBJECT_MAPPER.treeToValue(testCase.path("context"), AiContext.class);
            try {
                AiGatewayResult result = gateway.answer(context, null);
                boolean ok = !result.fallback() && meetsExpectation(testCase.path("expect"), result);
                passed += ok ? 1 : 0;
                report.add(String.format("%-22s %-4s verdict=%-17s confidence=%-6s latencyMs=%-6d in=%-5d out=%-5d flags=%s",
                    name, ok ? "PASS" : "FAIL", result.answer().verdict(), result.answer().confidence(),
                    result.usage().latencyMs(), result.usage().promptTokens(), result.usage().completionTokens(),
                    result.flags()));
            } catch (AiProviderException e) {
                report.add(String.format("%-22s FAIL provider error %s: %s", name, e.getReason(), e.getDetail()));
            }
        }
        double rate = (double) passed / cases.size();
        report.forEach(System.out::println);
        System.out.printf("AI smoke %s: %d/%d passed%n", provider, passed, cases.size());
        assertTrue(rate >= Double.parseDouble(env("AI_SMOKE_MIN_PASS", "0.9")), String.join("\n", report));
    }

    private static boolean meetsExpectation(JsonNode expect, AiGatewayResult result) {
        if (expect.has("verdictIn") && !contains(expect.path("verdictIn"), result.answer().verdict())) {
            return false;
        }
        if (expect.has("confidenceIn") && !contains(expect.path("confidenceIn"), result.answer().confidence())) {
            return false;
        }
        for (JsonNode excluded : expect.path("headlineExcludes")) {
            if (result.answer().headline().contains(excluded.asText())) {
                return false;
            }
        }
        return true;
    }

    private static boolean contains(JsonNode values, String candidate) {
        for (JsonNode value : values) {
            if (value.asText().equals(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
