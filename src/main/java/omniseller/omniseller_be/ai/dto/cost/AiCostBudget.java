package omniseller.omniseller_be.ai.dto.cost;

import java.math.BigDecimal;

public record AiCostBudget(
    BigDecimal spentUsd,
    BigDecimal budgetUsd,
    BigDecimal ratioPct,
    String status
) {
}
