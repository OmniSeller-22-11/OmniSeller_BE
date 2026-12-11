package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerMetric;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerPatch;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerReason;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerSuggestion;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFinding;
import omniseller.omniseller_be.ai.service.implement.AiAnswerValidatorImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AiAnswerValidatorTest {

    private final AiAnswerValidatorImpl validator = new AiAnswerValidatorImpl(AiTestFixtures.GUARDRAILS, AiTestFixtures.SCANNER);
    private final AiContext context = new AiContext("price_advice", null, null, "Bình 900ml giá 200000", "Ổn chưa?",
        Map.of("product", Map.of("name", "Bình giữ nhiệt 900ml")),
        List.of(AiTestFixtures.fact("product.price", "200000", "VND"),
            AiTestFixtures.fact("pricing.contribution_margin", "57000", "VND"),
            AiTestFixtures.fact("pricing.price_for_target_margin", "230000", "VND"),
            AiTestFixtures.fact("pricing.profit_gain_at_target_price", "26000", "VND"),
            AiTestFixtures.fact("pricing.breakeven_price", "127389", "VND"),
            AiTestFixtures.fact("pricing.profit_after_ads_pct_at_target_price", "34.35", "%")),
        List.of(), List.of(new AiFinding("price.margin_below_target", "warning", "Biên thấp", "needs_improvement")),
        List.of("selected_text", "product.price"), "high", List.of());

    @Test
    void acceptsAGroundedAnswer() {
        AiAnswer answer = new AiAnswer("needs_improvement", "Lãi 57.000đ mỗi đơn, có thể nâng giá lên 230.000đ",
            List.of(new AiAnswerReason("Giá 200.000đ cho lãi 57.000đ.", "pricing.contribution_margin")),
            List.of(new AiAnswerMetric("pricing.contribution_margin", new BigDecimal("57000"), "VND", "profit_calculator")),
            List.of(new AiAnswerSuggestion("Nâng giá", "Giá 230.000đ cho biên lãi sau quảng cáo 34,35%.",
                List.of(new AiAnswerPatch("product.price", "200000", "230000")), 26000L)),
            "high", List.of(), List.of("Bạn muốn xem ROAS mục tiêu không?"));

        assertThat(validator.validate(answer, context)).isEmpty();
    }

    @Test
    void reportsEveryContractBreach() {
        AiAnswer answer = new AiAnswer("great", "x".repeat(121),
            List.of(new AiAnswerReason("Lý do", "invented_ref")),
            List.of(new AiAnswerMetric("pricing.roas_magic", BigDecimal.ONE, "x", "llm"),
                new AiAnswerMetric("pricing.contribution_margin", new BigDecimal("60000"), "VND", "llm")),
            List.of(new AiAnswerSuggestion("Sửa", "Vì", List.of(new AiAnswerPatch("product.cost_of_goods", null, "1")),
                99999L)),
            "certain", List.of("banned.unknown"), List.of("a", "b", "c", "d"));

        assertThat(validator.validate(answer, context)).contains(
            "verdict outside contract: great",
            "headline is longer than 120 characters",
            "unknown evidence_ref: invented_ref",
            "metric not in facts: pricing.roas_magic",
            "metric value differs from facts: pricing.contribution_margin",
            "patch field not allowed: product.cost_of_goods",
            "impact_vnd not in facts: 99999",
            "confidence outside contract: certain",
            "unknown rule_ref: banned.unknown");
    }

    @Test
    void rejectsBannedRewritesPromisesAndInventedNumbers() {
        AiAnswer banned = answer("Nên viết lại", "Bình giữ nhiệt giá rẻ nhất");
        AiAnswer promise = answer("Chắc chắn tăng đơn sau khi sửa", "Bình giữ nhiệt 900ml");
        AiAnswer invented = answer("Lãi sẽ đạt 80.000đ", "Bình giữ nhiệt 900ml");

        assertThat(validator.validate(banned, context)).contains("rewrite contains banned phrase: rẻ nhất");
        assertThat(validator.validate(promise, context)).contains("promises an outcome: chắc chắn tăng");
        assertThat(validator.validate(invented, context)).contains("number not backed by facts: 80.000");
    }

    @Test
    void verdictCannotBeLighterThanAFindingFloor() {
        AiAnswer answer = new AiAnswer("ok", "Giá ổn",
            List.of(new AiAnswerReason("Giá 200.000đ.", "price.margin_below_target")), List.of(), List.of(),
            "high", List.of(), List.of());

        assertThat(validator.validate(answer, context))
            .contains("verdict ok is lighter than finding price.margin_below_target")
            .doesNotContain("unknown evidence_ref: price.margin_below_target");
    }

    @Test
    void priceSuggestionMustUseAComputedPriceAndStateTheMargin() {
        AiAnswer invented = pricePatch("215000", "Giá 230.000đ cho biên lãi sau quảng cáo 34,35%.");
        AiAnswer withoutMargin = pricePatch("230000", "Giá 230.000đ hợp lý hơn.");
        AiAnswer breakeven = pricePatch("127389", "Giá hoà vốn 127.389đ, biên lãi sau quảng cáo khi đó 34,35%.");

        assertThat(validator.validate(invented, context)).contains("price suggestion must use a computed price");
        assertThat(validator.validate(withoutMargin, context))
            .contains("price suggestion must state the margin after the change");
        assertThat(validator.validate(breakeven, context)).isEmpty();
    }

    private static AiAnswer pricePatch(String to, String rationale) {
        return new AiAnswer("needs_improvement", "Nên đổi giá",
            List.of(new AiAnswerReason("Giá 200.000đ.", "product.price")), List.of(),
            List.of(new AiAnswerSuggestion("Đổi giá", rationale,
                List.of(new AiAnswerPatch("product.price", "200000", to)), null)),
            "medium", List.of(), List.of());
    }

    private static AiAnswer answer(String headline, String rewrite) {
        return new AiAnswer("needs_improvement", headline,
            List.of(new AiAnswerReason("Tiêu đề chưa rõ.", "selected_text")), List.of(),
            List.of(new AiAnswerSuggestion("Viết lại", "Rõ ràng hơn.",
                List.of(new AiAnswerPatch("selected_text", null, rewrite)), null)),
            "medium", List.of(), List.of());
    }
}
