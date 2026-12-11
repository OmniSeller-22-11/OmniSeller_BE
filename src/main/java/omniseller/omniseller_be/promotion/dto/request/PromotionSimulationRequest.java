package omniseller.omniseller_be.promotion.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PromotionSimulationRequest(
    @NotBlank String promoType,
    @NotBlank String discountMode,
    @NotNull @PositiveOrZero BigDecimal discountValue,
    @PositiveOrZero Long maxDiscount,
    @PositiveOrZero Long minOrderValue,
    @Positive Integer usageLimit,
    @PositiveOrZero Long platformVoucherCost,
    Instant startsAt,
    Instant endsAt,
    @NotNull UUID shopId,
    @Size(max = 500) List<UUID> productIds,
    @DecimalMin("0") @DecimalMax("90") BigDecimal targetMarginPct,
    UUID excludePromotionId
) {
}
