package omniseller.omniseller_be.ai.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record AiPriceInputs(
    @Positive Long price,
    @PositiveOrZero Long costOfGoods,
    @PositiveOrZero Long shippingCost,
    @PositiveOrZero Long adCostPerOrder,
    @DecimalMin("0") @DecimalMax("90") BigDecimal targetMarginPct
) {
}
