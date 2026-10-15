package omniseller.omniseller_be.product.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

public record CostProfileRequest(
    @NotNull UUID productId,
    @NotNull UUID shopId,
    @NotNull BigDecimal platformFeePct,
    @NotNull @PositiveOrZero Long shippingCost,
    @NotNull @PositiveOrZero Long adCostPerOrder
) {
}
