package omniseller.omniseller_be.common.dto;

import java.time.LocalDate;

public record ImportedAdStat(
    int rowNumber,
    LocalDate date,
    String externalCampaignId,
    String campaignName,
    long spend,
    long gmv,
    int orders,
    Long impressions,
    Long clicks
) {
}
