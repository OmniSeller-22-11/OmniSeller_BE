package omniseller.omniseller_be.promotion.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PromotionRequest(
    @NotBlank String promoType,
    @NotBlank String discountMode,
    @NotNull @Positive BigDecimal discountValue,
    Long maxDiscount,
    Long minOrderValue,
    @NotNull Instant startsAt,
    @NotNull Instant endsAt,
    List<String> appliedShopIds,
    @Positive Integer usageLimit,
    @PositiveOrZero Long platformVoucherCost
) {
}
