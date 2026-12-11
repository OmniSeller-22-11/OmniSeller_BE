package omniseller.omniseller_be.order.dto.response;

import java.math.BigDecimal;

public record ReportTotals(
    long gmv,
    long orders,
    long aov,
    long cancelledOrders,
    long cancelledGmv,
    long profit,
    long itemRevenue,
    long costedRevenue,
    BigDecimal profitCoveragePct
) {
}
