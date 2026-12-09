package omniseller.omniseller_be.product.dto.response;

import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.enums.FeeType;

import java.math.BigDecimal;
import java.util.List;

public record PricingResponse(
    ProfitBreakdown breakdown,
    List<FeeType> missingFeeTypes,
    Long breakevenPrice,
    BigDecimal targetMarginPct,
    Long priceForTargetMargin,
    BigDecimal targetRoas,
    BigDecimal targetRoasReported
) {
}
