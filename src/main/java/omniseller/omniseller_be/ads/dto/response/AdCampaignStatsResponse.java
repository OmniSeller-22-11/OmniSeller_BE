package omniseller.omniseller_be.ads.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record AdCampaignStatsResponse(
    UUID campaignId,
    String name,
    UUID productId,
    UUID shopId,
    String channelAdType,
    long dailyBudget,
    long budgetScaleDown,
    long budgetScaleUp,
    LocalDate asOf,
    Integer lastDataDaysAgo,
    boolean stale,
    AdWindowStats shortWindow,
    AdWindowStats longWindow
) {
}
