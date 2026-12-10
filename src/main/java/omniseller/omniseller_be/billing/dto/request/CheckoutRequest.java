package omniseller.omniseller_be.billing.dto.request;

import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(@NotNull Integer planId, String billingCycle) {
}
