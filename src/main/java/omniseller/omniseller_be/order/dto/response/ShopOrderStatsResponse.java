package omniseller.omniseller_be.order.dto.response;

public record ShopOrderStatsResponse(
    int windowDays,
    long orders,
    long gmv,
    long completedOrders,
    long cancelledOrders,
    int dataSpanDays
) {
}
