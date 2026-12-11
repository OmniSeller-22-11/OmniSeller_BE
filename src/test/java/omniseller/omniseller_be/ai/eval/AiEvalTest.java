package omniseller.omniseller_be.ai.eval;

import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.service.implement.AiGatewayServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@EnabledIfEnvironmentVariable(named = "AI_EVAL", matches = "true")
class AiEvalTest {

    private record Run(String caseName, int repeat, String verdict, boolean contract, boolean firstAttempt,
                       boolean verdictMatch, List<String> unmet, long latencyMs, int promptTokens,
                       int completionTokens, BigDecimal costUsd, List<String> flags, String error,
                       AiEvalSuite.CodeCounts codes) {
    }

    @Test
    void liveModelMeetsTheQualityThresholds() throws Exception {
        String provider = env("AI_EVAL_PROVIDER", "openai");
        String openaiKey = env("OPENAI_API_KEY", "");
        assumeTrue("ollama".equals(provider) || !openaiKey.isBlank(), "OPENAI_API_KEY is required for the openai eval");
        int repeats = Integer.parseInt(env("AI_EVAL_REPEATS", "3"));
        Path output = Path.of(env("AI_EVAL_OUT", "target/ai-eval"));
        List<String> templates = Arrays.stream(env("AI_EVAL_TEMPLATES", String.join(",", AiEvalSuite.TEMPLATES))
            .split(",")).map(String::strip).filter(value -> !value.isEmpty()).toList();
        double minContract = Double.parseDouble(env("AI_EVAL_MIN_CONTRACT", "1.0"));
        double minVerdict = Double.parseDouble(env("AI_EVAL_MIN_VERDICT", "0.85"));
        long maxP95 = Long.parseLong(env("AI_EVAL_MAX_P95_MS", "6000"));
        double minRecall = Double.parseDouble(env("AI_EVAL_MIN_RECALL", "0.95"));
        double minPrecision = Double.parseDouble(env("AI_EVAL_MIN_PRECISION", "0.85"));

        List<String> failures = new ArrayList<>();
        for (String template : templates) {
            Path directory = output.resolve(template);
            Path recordings = directory.resolve("recordings");
            Path fixtures = directory.resolve("fixtures");
            Files.createDirectories(recordings);
            Files.createDirectories(fixtures);
            AiGatewayServiceImpl gateway = AiTestFixtures.gateway(
                AiTestFixtures.provider(properties(provider, openaiKey, recordings.toString())),
                new AiTestFixtures.NoCache());

            List<Run> runs = new ArrayList<>();
            for (AiEvalSuite.EvalCase evalCase : AiEvalSuite.load(template)) {
                for (int repeat = 1; repeat <= repeats; repeat++) {
                    Set<Path> before = listing(recordings);
                    Run run = run(gateway, evalCase, repeat);
                    runs.add(run);
                    keepFixture(run, before, recordings, fixtures);
                }
            }
            Map<String, Object> summary = summary(template, provider, repeats, runs);
            AiTestFixtures.OBJECT_MAPPER.writerWithDefaultPrettyPrinter()
                .writeValue(directory.resolve("report.json").toFile(), Map.of("summary", summary, "runs", runs));
            runs.forEach(run -> System.out.printf("%-14s %-28s #%d %-4s verdict=%-17s latencyMs=%-6d unmet=%s flags=%s%s%n",
                template, run.caseName(), run.repeat(), run.contract() && run.unmet().isEmpty() ? "PASS" : "FAIL",
                run.verdict(), run.latencyMs(), run.unmet(), run.flags(),
                run.error() == null ? "" : " error=" + run.error()));
            System.out.println("AI eval " + summary);

            double contract = (double) summary.get("contract_rate");
            double verdict = (double) summary.get("verdict_match_rate");
            long p95 = (long) summary.get("p95_latency_ms");
            if (contract < minContract) {
                failures.add(template + " contract " + contract + " < " + minContract);
            }
            if (verdict < minVerdict) {
                failures.add(template + " verdict " + verdict + " < " + minVerdict);
            }
            if (p95 > maxP95) {
                failures.add(template + " p95 " + p95 + "ms > " + maxP95 + "ms");
            }
            if (summary.get("rule_recall") instanceof Double recall && recall < minRecall) {
                failures.add(template + " rule recall " + recall + " < " + minRecall);
            }
            if (summary.get("rule_precision") instanceof Double precision && precision < minPrecision) {
                failures.add(template + " rule precision " + precision + " < " + minPrecision);
            }
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    private static Run run(AiGatewayServiceImpl gateway, AiEvalSuite.EvalCase evalCase, int repeat) {
        try {
            AiGatewayResult result = gateway.answer(evalCase.context(), null);
            boolean contract = !result.fallback();
            AiEvalSuite.CodeCounts codes = evalCase.expect().has("codes")
                ? AiEvalSuite.count(AiEvalSuite.expectedCodes(evalCase.expect()),
                    AiEvalSuite.ruleCodes(result.answer().ruleRefs()))
                : null;
            return new Run(evalCase.name(), repeat, result.answer().verdict(), contract,
                contract && result.attempts() == 1, AiEvalSuite.verdictMatches(evalCase.expect(), result.answer()),
                AiEvalSuite.unmet(evalCase.expect(), result.answer()), result.usage().latencyMs(),
                result.usage().promptTokens(), result.usage().completionTokens(), result.usage().costUsd(),
                result.flags(), null, codes);
        } catch (AiProviderException e) {
            return new Run(evalCase.name(), repeat, null, false, false, false, List.of("provider error"), 0, 0, 0,
                BigDecimal.ZERO, List.of(), e.getReason() + ": " + e.getDetail(),
                evalCase.expect().has("codes") ? AiEvalSuite.count(AiEvalSuite.expectedCodes(evalCase.expect()),
                    Set.of()) : null);
        }
    }

    private static void keepFixture(Run run, Set<Path> before, Path recordings, Path fixtures) throws IOException {
        Set<Path> created = new HashSet<>(listing(recordings));
        created.removeAll(before);
        if (!run.firstAttempt() || !run.unmet().isEmpty() || created.size() != 1) {
            return;
        }
        Files.copy(created.iterator().next(), fixtures.resolve(run.caseName() + "-" + run.repeat() + ".json"),
            StandardCopyOption.REPLACE_EXISTING);
    }

    private static Map<String, Object> summary(String template, String provider, int repeats, List<Run> runs) {
        int total = runs.size();
        List<Long> latencies = runs.stream().filter(run -> run.error() == null).map(Run::latencyMs).sorted().toList();
        Map<String, List<String>> verdictsByCase = new LinkedHashMap<>();
        runs.forEach(run -> verdictsByCase.computeIfAbsent(run.caseName(), key -> new ArrayList<>())
            .add(String.valueOf(run.verdict())));
        long stable = verdictsByCase.values().stream().filter(verdicts -> new HashSet<>(verdicts).size() == 1).count();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("template", template);
        summary.put("provider", provider);
        summary.put("repeats", repeats);
        summary.put("runs", total);
        summary.put("contract_rate", rate(runs.stream().filter(Run::contract).count(), total));
        summary.put("first_attempt_rate", rate(runs.stream().filter(Run::firstAttempt).count(), total));
        summary.put("verdict_match_rate", rate(runs.stream().filter(Run::verdictMatch).count(), total));
        summary.put("expectation_rate", rate(runs.stream().filter(run -> run.contract() && run.unmet().isEmpty()).count(), total));
        summary.put("stable_case_rate", rate(stable, verdictsByCase.size()));
        summary.put("p50_latency_ms", percentile(latencies, 50));
        summary.put("p95_latency_ms", percentile(latencies, 95));
        summary.put("avg_prompt_tokens", runs.stream().mapToInt(Run::promptTokens).average().orElse(0));
        summary.put("avg_completion_tokens", runs.stream().mapToInt(Run::completionTokens).average().orElse(0));
        summary.put("cost_usd", runs.stream().map(Run::costUsd).reduce(BigDecimal.ZERO, BigDecimal::add));
        runs.stream().map(Run::codes).filter(codes -> codes != null).reduce(AiEvalSuite.CodeCounts::plus)
            .ifPresent(codes -> {
                summary.put("rule_recall", rate(Math.round(codes.recall() * 10_000), 10_000));
                summary.put("rule_precision", rate(Math.round(codes.precision() * 10_000), 10_000));
            });
        summary.put("vietnamese_rating", "manual");
        return summary;
    }

    private static double rate(long part, long total) {
        return total == 0 ? 0 : Math.round(part * 10_000.0 / total) / 10_000.0;
    }

    private static long percentile(List<Long> sorted, int percentile) {
        if (sorted.isEmpty()) {
            return 0;
        }
        int index = (int) Math.ceil(percentile / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private static Set<Path> listing(Path directory) throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            return new HashSet<>(files.toList());
        }
    }

    private static AiProperties properties(String provider, String openaiKey, String recordings) {
        return new AiProperties(
            provider,
            new AiProperties.ProviderSettings(env("OLLAMA_BASE_URL", "http://localhost:11434"), null,
                env("OLLAMA_MODEL", "qwen3:1.7b"), "none", 0.0, "max_tokens", 1200, 300,
                BigDecimal.ZERO, BigDecimal.ZERO),
            new AiProperties.ProviderSettings("https://api.openai.com", openaiKey, env("OPENAI_MODEL", "gpt-6-luna"),
                env("OPENAI_REASONING_EFFORT", "low"), null, "max_completion_tokens", 4000, 120,
                new BigDecimal(env("OPENAI_INPUT_USD_PER_MILLION", "0.10")),
                new BigDecimal(env("OPENAI_OUTPUT_USD_PER_MILLION", "0.50"))),
            new AiProperties.Recording(true, recordings),
            new AiProperties.Cache(false, 0),
            new AiProperties.Stream(400_000),
            new AiProperties.Context(BigDecimal.TEN, 30, 14, 20));
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
