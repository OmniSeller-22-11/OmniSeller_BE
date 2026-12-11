package omniseller.omniseller_be.ai.dto.cost;

import java.math.BigDecimal;
import java.util.List;

public record AiCostReport(
    int days,
    BigDecimal totalCostUsd,
    long requests,
    long background,
    BigDecimal cachedPct,
    BigDecimal fallbackPct,
    BigDecimal costPerRequestUsd,
    Long latencyP95Ms,
    AiCostBudget today,
    AiCostBudget month,
    List<AiCostDay> daily,
    List<AiCostWorkspace> topWorkspaces,
    String provider,
    String model
) {
}
