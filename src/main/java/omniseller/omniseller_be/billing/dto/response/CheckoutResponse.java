package omniseller.omniseller_be.billing.dto.response;

public record CheckoutResponse(
    PlanQuote quote,
    Long orderCode,
    String checkoutUrl,
    SubscriptionResponse subscription
) {
}
