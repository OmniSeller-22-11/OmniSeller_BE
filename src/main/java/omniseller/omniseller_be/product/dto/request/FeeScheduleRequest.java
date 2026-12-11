package omniseller.omniseller_be.product.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FeeScheduleRequest(
    @NotNull Channel channel,
    @NotNull FeeType feeType,
    @Size(max = 100) String categoryCode,
    ShopType shopType,
    @NotNull @DecimalMin(value = "0") @DecimalMax(value = "99.999") BigDecimal ratePct,
    @PositiveOrZero Long fixedAmount,
    @PositiveOrZero Long capAmount,
    FeeBase feeBase,
    @NotNull LocalDate effectiveFrom,
    LocalDate effectiveTo,
    @NotNull @Size(min = 8) String sourceUrl,
    @Size(max = 255) String note
) {
}
