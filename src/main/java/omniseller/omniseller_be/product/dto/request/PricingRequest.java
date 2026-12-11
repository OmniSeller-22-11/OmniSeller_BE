package omniseller.omniseller_be.product.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record PricingRequest(
    @NotNull UUID shopId,
    @NotNull @Positive Long price,
    @NotNull @PositiveOrZero Long costOfGoods,
    @PositiveOrZero Long shippingCost,
    @PositiveOrZero Long packagingCost,
    @PositiveOrZero Long shopVoucher,
    @PositiveOrZero Long adCostPerOrder,
    @Size(max = 100) String categoryCode,
    @DecimalMin(value = "1") @DecimalMax(value = "100") BigDecimal deliveredRatePct,
    @DecimalMin(value = "0") @DecimalMax(value = "90") BigDecimal targetMarginPct
) {
}
