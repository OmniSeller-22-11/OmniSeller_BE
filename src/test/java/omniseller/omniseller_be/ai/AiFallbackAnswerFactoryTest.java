package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.service.implement.AiAnswerValidatorImpl;
import omniseller.omniseller_be.ai.service.implement.AiFallbackAnswerFactoryImpl;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AiFallbackAnswerFactoryTest {

    private final AiFallbackAnswerFactoryImpl factory = new AiFallbackAnswerFactoryImpl(AiTestFixtures.GUARDRAILS);
    private final AiAnswerValidatorImpl validator = new AiAnswerValidatorImpl(AiTestFixtures.GUARDRAILS);

    @Test
    void losingPriceProducesARiskyVerdictWithAPricePatchThatPassesTheValidator() {
        AiContext context = new AiContext("price_advice", null, null, "Giá này ổn chưa?", "Ổn chưa?", Map.of(),
            List.of(AiTestFixtures.fact("product.price", "100000", "VND"),
                AiTestFixtures.fact("pricing.contribution_margin", "-12000", "VND"),
                AiTestFixtures.fact("pricing.price_for_target_margin", "131000", "VND"),
                AiTestFixtures.fact("pricing.profit_gain_at_target_price", "25100", "VND")),
            List.of(), List.of("selected_text", "product.price"), "high", List.of());

        AiAnswer answer = factory.build(context);

        assertThat(answer.verdict()).isEqualTo("risky");
        assertThat(answer.headline()).isEqualTo("Giá hiện tại lỗ 12.000đ mỗi đơn trước quảng cáo");
        assertThat(answer.suggestions().getFirst().patch().getFirst().to()).isEqualTo("131000");
        assertThat(answer.suggestions().getFirst().impactVnd()).isEqualTo(25100L);
        assertThat(answer.confidence()).isEqualTo("low");
        assertThat(validator.validate(answer, context)).isEmpty();
    }

    @Test
    void longTitleNeedsImprovementAndCleanTextIsOk() {
        String longTitle = "Bình giữ nhiệt ".repeat(10);
        AiContext tooLong = AiTestFixtures.context("listing_check", longTitle,
            List.of(AiTestFixtures.fact("text.selected_length", String.valueOf(longTitle.length()), "ký tự")));
        AiContext clean = AiTestFixtures.context("content_check", "Bình giữ nhiệt inox", List.of());

        assertThat(factory.build(tooLong).verdict()).isEqualTo("needs_improvement");
        assertThat(factory.build(clean).verdict()).isEqualTo("ok");
        assertThat(validator.validate(factory.build(clean), clean)).isEmpty();
    }

    @Test
    void smokeCasesAreValidContextsWhoseRuleAnswersPassTheValidator() throws Exception {
        JsonNode cases;
        try (InputStream input = new ClassPathResource("ai-smoke/cases.json").getInputStream()) {
            cases = AiTestFixtures.OBJECT_MAPPER.readTree(input);
        }
        assertThat(cases.size()).isGreaterThanOrEqualTo(10);
        for (JsonNode testCase : cases) {
            AiContext context = AiTestFixtures.OBJECT_MAPPER.treeToValue(testCase.path("context"), AiContext.class);
            assertThat(validator.validate(factory.build(context), context))
                .as(testCase.path("name").asText())
                .isEmpty();
        }
    }
}
