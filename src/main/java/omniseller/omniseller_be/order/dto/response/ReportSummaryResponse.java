package omniseller.omniseller_be.order.dto.response;

import java.math.BigDecimal;

public record ReportSummaryResponse(
    Long totalGmv,
    Long totalOrders,
    Long totalNetProfit,
    BigDecimal avgRoas
) {
}
