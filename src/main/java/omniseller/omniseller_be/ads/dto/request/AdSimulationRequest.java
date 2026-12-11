package omniseller.omniseller_be.ads.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

public record AdSimulationRequest(
    @NotNull UUID productId,
    @NotNull UUID shopId,
    @NotNull @PositiveOrZero Long dailyBudget,
    @DecimalMin("0") @DecimalMax("1000") BigDecimal roas,
    @DecimalMin("0") @DecimalMax("90") BigDecimal targetMarginPct
) {
}
