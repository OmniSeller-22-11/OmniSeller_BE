package omniseller.omniseller_be.product.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProfitBreakdown(
    long price,
    long costOfGoods,
    List<FeeAmount> fees,
    long totalFees,
    long shippingCost,
    long packagingCost,
    long shopVoucher,
    long contributionMargin,
    BigDecimal contributionMarginPct,
    long adCostPerOrder,
    long profitAfterAds,
    BigDecimal profitAfterAdsPct,
    BigDecimal deliveredRate,
    BigDecimal breakevenRoas,
    BigDecimal breakevenRoasReported
) {
}
