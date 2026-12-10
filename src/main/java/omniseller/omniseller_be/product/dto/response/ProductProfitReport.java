package omniseller.omniseller_be.product.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ProductProfitReport(
    List<ProductProfitRow> rows,
    int pricedCount,
    int losingCount,
    BigDecimal averageMarginPct,
    Long averageProfitPerOrder,
    int missingCostCount,
    long unlistedCount,
    boolean truncated,
    BigDecimal targetMarginPct
) {
}
