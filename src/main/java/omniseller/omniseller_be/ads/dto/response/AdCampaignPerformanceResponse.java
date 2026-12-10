package omniseller.omniseller_be.ads.dto.response;

import java.util.List;

public record AdCampaignPerformanceResponse(
    AdCampaignStatsResponse stats,
    List<AdDailyPoint> daily,
    AdEconomicsResponse economics,
    String healthStatus,
    String economicsNote
) {
}
