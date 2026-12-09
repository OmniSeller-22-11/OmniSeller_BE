package omniseller.omniseller_be.ai.dto.context;

import java.math.BigDecimal;

public record AiFact(
    String key,
    String label,
    BigDecimal value,
    String unit,
    String source
) {
}
