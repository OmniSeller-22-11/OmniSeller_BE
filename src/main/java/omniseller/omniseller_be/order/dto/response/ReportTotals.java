package omniseller.omniseller_be.order.dto.response;

public record ReportTotals(
    long gmv,
    long orders,
    long aov,
    long cancelledOrders,
    long cancelledGmv
) {
}
