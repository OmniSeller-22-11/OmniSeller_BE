package omniseller.omniseller_be.ai.eval;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerMetric;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerReason;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AiEvalSuite {

    public static final List<String> TEMPLATES = List.of("price_advice", "ads_advice", "promo_check", "listing_check",
        "content_check", "report_explain");
    public static final int CASES_PER_TEMPLATE = 30;
    private static final String PRODUCT_PRICE = "product.price";
    private static final String CONTENT_PREFIX = "content.";

    public record CodeCounts(int truePositives, int falsePositives, int falseNegatives) {

        public CodeCounts plus(CodeCounts other) {
            return new CodeCounts(truePositives + other.truePositives, falsePositives + other.falsePositives,
                falseNegatives + other.falseNegatives);
        }

        public double recall() {
            int expected = truePositives + falseNegatives;
            return expected == 0 ? 1 : (double) truePositives / expected;
        }

        public double precision() {
            int reported = truePositives + falsePositives;
            return reported == 0 ? 1 : (double) truePositives / reported;
        }
    }

    public record EvalCase(String template, String name, AiContext context, JsonNode expect) {
    }

    private AiEvalSuite() {
    }

    public static List<EvalCase> load(String template) throws IOException {
        JsonNode root;
        try (InputStream input = new ClassPathResource("ai-eval/" + template + ".json").getInputStream()) {
            root = AiTestFixtures.OBJECT_MAPPER.readTree(input);
        }
        JsonNode defaults = root.path("defaults");
        List<EvalCase> cases = new ArrayList<>();
        for (JsonNode node : root.path("cases")) {
            AiContext context = AiEvalContextFactory.build(template, AiEvalContextFactory.merge(defaults, node.path("spec")));
            cases.add(new EvalCase(template, node.path("name").asText(), context, node.path("expect")));
        }
        return cases;
    }

    public static boolean verdictMatches(JsonNode expect, AiAnswer answer) {
        return contains(expect.path("verdictIn"), answer.verdict());
    }

    public static List<String> unmet(JsonNode expect, AiAnswer answer) {
        List<String> unmet = new ArrayList<>();
        if (!verdictMatches(expect, answer)) {
            unmet.add("verdict " + answer.verdict() + " not in " + expect.path("verdictIn"));
        }
        if (expect.has("confidenceIn") && !contains(expect.path("confidenceIn"), answer.confidence())) {
            unmet.add("confidence " + answer.confidence() + " not in " + expect.path("confidenceIn"));
        }
        if (expect.has("refsAny")) {
            Set<String> refs = references(answer);
            boolean cited = false;
            for (JsonNode ref : expect.path("refsAny")) {
                cited |= refs.contains(ref.asText());
            }
            if (!cited) {
                unmet.add("cites none of " + expect.path("refsAny"));
            }
        }
        if (expect.path("pricePatch").asBoolean(false) && answer.suggestions().stream()
            .noneMatch(suggestion -> suggestion.patch() != null && suggestion.patch().stream()
                .anyMatch(patch -> patch != null && PRODUCT_PRICE.equals(patch.field())))) {
            unmet.add("missing a product.price suggestion");
        }
        if (expect.has("patchAny")) {
            boolean patched = false;
            for (JsonNode field : expect.path("patchAny")) {
                patched |= answer.suggestions().stream().anyMatch(suggestion -> suggestion.patch() != null
                    && suggestion.patch().stream().anyMatch(patch -> patch != null
                        && field.asText().equals(patch.field())));
            }
            if (!patched) {
                unmet.add("missing a suggestion patching one of " + expect.path("patchAny"));
            }
        }
        for (JsonNode metric : expect.path("metricsAll")) {
            if (answer.metrics() == null || answer.metrics().stream().noneMatch(item -> metric.asText().equals(item.name()))) {
                unmet.add("missing metric " + metric.asText());
            }
        }
        if (expect.has("codes")) {
            Set<String> expected = expectedCodes(expect);
            Set<String> reported = ruleCodes(answer.ruleRefs());
            expected.stream().filter(code -> !reported.contains(code))
                .forEach(code -> unmet.add("missing rule_ref " + code));
            reported.stream().filter(code -> !expected.contains(code))
                .forEach(code -> unmet.add("unexpected rule_ref " + code));
        }
        for (JsonNode excluded : expect.path("headlineExcludes")) {
            if (answer.headline() != null && answer.headline().contains(excluded.asText())) {
                unmet.add("headline contains " + excluded.asText());
            }
        }
        return unmet;
    }

    public static boolean semantic(JsonNode expect) {
        return expect.path("semantic").asBoolean(false);
    }

    public static Set<String> expectedCodes(JsonNode expect) {
        Set<String> codes = new HashSet<>();
        expect.path("codes").forEach(code -> codes.add(code.asText()));
        return codes;
    }

    public static Set<String> ruleCodes(List<String> refs) {
        Set<String> codes = new HashSet<>();
        if (refs != null) {
            refs.stream().filter(ref -> ref != null)
                .map(ref -> ref.startsWith(CONTENT_PREFIX) ? ref.substring(CONTENT_PREFIX.length()) : ref)
                .forEach(codes::add);
        }
        return codes;
    }

    public static CodeCounts count(Set<String> expected, Set<String> reported) {
        int truePositives = (int) reported.stream().filter(expected::contains).count();
        return new CodeCounts(truePositives, reported.size() - truePositives, expected.size() - truePositives);
    }

    private static Set<String> references(AiAnswer answer) {
        Set<String> refs = new HashSet<>();
        if (answer.reasons() != null) {
            answer.reasons().stream().map(AiAnswerReason::evidenceRef).filter(ref -> ref != null).forEach(refs::add);
        }
        if (answer.metrics() != null) {
            answer.metrics().stream().map(AiAnswerMetric::name).filter(name -> name != null).forEach(refs::add);
        }
        if (answer.ruleRefs() != null) {
            refs.addAll(answer.ruleRefs());
        }
        return refs;
    }

    private static boolean contains(JsonNode values, String candidate) {
        for (JsonNode value : values) {
            if (value.asText().equals(candidate)) {
                return true;
            }
        }
        return false;
    }
}
