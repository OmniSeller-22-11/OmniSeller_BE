package omniseller.omniseller_be.promotion.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PromotionSimulationResponse(
    UUID shopId,
    String promoType,
    String discountMode,
    BigDecimal discountValue,
    Long maxDiscount,
    Long minOrderValue,
    Integer usageLimit,
    long platformVoucherCost,
    BigDecimal targetMarginPct,
    List<PromotionSkuResult> skus,
    List<PromotionCheck> checks,
    int skuCount,
    int lossSkuCount,
    int lowSkuCount,
    int missingCostCount,
    Long maxDiscountPerOrder,
    Long maxBudget,
    BigDecimal safeDiscountValue,
    Long safeMaxDiscount,
    List<String> missingFeeTypes
) {
}
