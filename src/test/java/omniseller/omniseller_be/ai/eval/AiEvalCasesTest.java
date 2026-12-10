package omniseller.omniseller_be.ai.eval;

import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.service.implement.AiAnswerValidatorImpl;
import omniseller.omniseller_be.ai.service.implement.AiFallbackAnswerFactoryImpl;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiEvalCasesTest {

    private final AiFallbackAnswerFactoryImpl fallback = new AiFallbackAnswerFactoryImpl(AiTestFixtures.GUARDRAILS);
    private final AiAnswerValidatorImpl validator = new AiAnswerValidatorImpl(AiTestFixtures.GUARDRAILS);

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
}
