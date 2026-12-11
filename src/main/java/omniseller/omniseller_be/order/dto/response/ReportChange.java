package omniseller.omniseller_be.order.dto.response;

import java.math.BigDecimal;

public record ReportChange(
    long gmvChange,
    BigDecimal gmvChangePct,
    long ordersChange,
    long aovChange,
    long ordersEffect,
    long aovEffect,
    long profitChange
) {
}
