package omniseller.omniseller_be.product.dto.response;

import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FeeScheduleResponse(
    Long id,
    Channel channel,
    FeeType feeType,
    String categoryCode,
    ShopType shopType,
    BigDecimal ratePct,
    Long fixedAmount,
    Long capAmount,
    FeeBase feeBase,
    LocalDate effectiveFrom,
    LocalDate effectiveTo,
    String sourceUrl,
    String note
) {
}
