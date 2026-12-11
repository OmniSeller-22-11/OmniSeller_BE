package omniseller.omniseller_be.ai.eval;

import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.service.implement.AiAnswerValidatorImpl;
import omniseller.omniseller_be.ai.service.implement.AiFallbackAnswerFactoryImpl;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiEvalCasesTest {

    private static final String CONTENT_TEMPLATE = "content_check";
    private static final String SELECTED_TEXT = "selected_text";
    private static final String REPORT_TEMPLATE = "report_explain";
    private static final double MIN_RECALL = 0.95;
    private static final double MIN_PRECISION = 0.85;

    private final AiFallbackAnswerFactoryImpl fallback = new AiFallbackAnswerFactoryImpl(AiTestFixtures.GUARDRAILS);
    private final AiAnswerValidatorImpl validator = new AiAnswerValidatorImpl(AiTestFixtures.GUARDRAILS, AiTestFixtures.SCANNER);

    @Test
    void everyTemplateHasThirtyUniquelyNamedCases() throws IOException {
        for (String template : AiEvalSuite.TEMPLATES) {
            List<AiEvalSuite.EvalCase> cases = AiEvalSuite.load(template);
            Set<String> names = new HashSet<>();
            cases.forEach(evalCase -> names.add(evalCase.name()));
            assertEquals(AiEvalSuite.CASES_PER_TEMPLATE, cases.size(), template);
            assertEquals(cases.size(), names.size(), template + " has duplicate case names");
        }
    }

    @TestFactory
    List<DynamicTest> ruleBasedAnswersMeetTheLabelsAndTheContract() throws IOException {
        List<DynamicTest> tests = new ArrayList<>();
        for (String template : AiEvalSuite.TEMPLATES) {
            for (AiEvalSuite.EvalCase evalCase : AiEvalSuite.load(template)) {
                tests.add(DynamicTest.dynamicTest(template + "/" + evalCase.name(), () -> {
                    AiAnswer answer = fallback.build(evalCase.context());
                    assertEquals(List.of(), validator.validate(answer, evalCase.context()), "contract");
                    if (AiEvalSuite.semantic(evalCase.expect())) {
                        return;
                    }
                    assertEquals(List.of(), AiEvalSuite.unmet(evalCase.expect(), answer), "labels");
                    if (evalCase.expect().has("confidenceIn")) {
                        assertEquals(evalCase.expect().path("confidenceIn").get(0).asText(),
                            evalCase.context().confidenceCeiling(), "confidence ceiling");
                    }
                }));
            }
        }
        return tests;
    }

    @Test
    void reportDecompositionsAddUpToTheirTotals() throws IOException {
        for (AiEvalSuite.EvalCase evalCase : AiEvalSuite.load(REPORT_TEMPLATE)) {
            AiContext context = evalCase.context();
            BigDecimal gmv = value(context, "report.gmv");
            BigDecimal channels = sum(context, key -> key.startsWith("report.channel.") && key.endsWith(".gmv"));
            BigDecimal skus = sum(context, key -> key.startsWith("report.sku_") && key.endsWith(".gmv"))
                .add(value(context, "report.other_skus_gmv")).add(value(context, "report.order_adjustment"));
            assertEquals(0, gmv.compareTo(channels), evalCase.name() + " channels");
            assertEquals(0, gmv.compareTo(skus), evalCase.name() + " skus");
            if (context.fact("report.gmv_change").isPresent()) {
                assertEquals(0, value(context, "report.gmv_change").compareTo(
                    value(context, "report.orders_effect").add(value(context, "report.aov_effect"))),
                    evalCase.name() + " orders x average order");
            }
        }
    }

    private static BigDecimal value(AiContext context, String key) {
        return context.fact(key).map(AiFact::value).orElse(BigDecimal.ZERO);
    }

    private static BigDecimal sum(AiContext context, Predicate<String> key) {
        return context.facts().stream().filter(fact -> key.test(fact.key())).map(AiFact::value)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void contentRulePackMeetsRecallAndPrecisionAndRewritesClean() throws IOException {
        AiEvalSuite.CodeCounts total = new AiEvalSuite.CodeCounts(0, 0, 0);
        List<String> unclean = new ArrayList<>();
        for (AiEvalSuite.EvalCase evalCase : AiEvalSuite.load(CONTENT_TEMPLATE)) {
            Set<String> detected = new HashSet<>();
            evalCase.context().ruleHits().forEach(hit -> detected.add(hit.code()));
            total = total.plus(AiEvalSuite.count(AiEvalSuite.expectedCodes(evalCase.expect()), detected));
            String channel = String.valueOf(evalCase.context().objects().get("shop").get("channel"));
            fallback.build(evalCase.context()).suggestions().stream()
                .flatMap(suggestion -> suggestion.patch().stream())
                .filter(patch -> SELECTED_TEXT.equals(patch.field()))
                .filter(patch -> !AiTestFixtures.SCANNER.scan(String.valueOf(patch.to()), channel).isEmpty())
                .forEach(patch -> unclean.add(evalCase.name() + ": " + patch.to()));
        }
        System.out.printf("content rule pack recall=%.4f precision=%.4f %s%n", total.recall(), total.precision(), total);
        assertTrue(total.recall() >= MIN_RECALL, "recall " + total.recall());
        assertTrue(total.precision() >= MIN_PRECISION, "precision " + total.precision());
        assertEquals(List.of(), unclean, "rewrites still violate");
    }
}
