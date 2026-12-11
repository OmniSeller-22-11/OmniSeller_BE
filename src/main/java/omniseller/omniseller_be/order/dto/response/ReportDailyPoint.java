package omniseller.omniseller_be.order.dto.response;

import java.time.LocalDate;

public record ReportDailyPoint(
    LocalDate date,
    long gmv,
    long orders,
    long aov,
    long cancelledOrders,
    long profit,
    boolean current
) {
}
