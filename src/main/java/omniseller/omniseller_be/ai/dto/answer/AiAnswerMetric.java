package omniseller.omniseller_be.ai.dto.answer;

import java.math.BigDecimal;

public record AiAnswerMetric(
    String name,
    BigDecimal value,
    String unit,
    String source
) {
}
