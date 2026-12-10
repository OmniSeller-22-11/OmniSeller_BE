package omniseller.omniseller_be.ads.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record AdEconomicsResponse(
    long price,
    long contributionMargin,
    BigDecimal contributionMarginPct,
    BigDecimal breakevenRoas,
    BigDecimal targetRoas,
    BigDecimal targetMarginPct,
    long dailyBudget,
    BigDecimal roas,
    Long expectedDailyGmv,
    BigDecimal expectedDailyOrders,
    Long expectedDailyProfit,
    Long expectedPeriodProfit,
    int projectionDays,
    Boolean profitable,
    List<String> missingFeeTypes
) {
}
