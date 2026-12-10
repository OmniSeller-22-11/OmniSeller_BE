package omniseller.omniseller_be.order.dto.response;

import java.math.BigDecimal;

public record ReportSummaryResponse(
    Integer days,
    Long totalGmv,
    Long totalOrders,
    Long totalNetProfit,
    BigDecimal profitCoveragePct,
    BigDecimal avgRoas
) {
}
