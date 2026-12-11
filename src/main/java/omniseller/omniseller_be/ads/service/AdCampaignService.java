package omniseller.omniseller_be.ads.service;

import omniseller.omniseller_be.ads.dto.request.AdCampaignRequest;
import omniseller.omniseller_be.ads.dto.request.AdSimulationRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignPerformanceResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignStatsResponse;
import omniseller.omniseller_be.ads.dto.response.AdEconomicsResponse;

import java.util.List;
import java.util.UUID;

public interface AdCampaignService {

    List<AdCampaignResponse> getByWorkspace(UUID workspaceId);

    AdCampaignResponse create(UUID workspaceId, AdCampaignRequest request);

    AdCampaignResponse getById(UUID workspaceId, UUID campaignId);

    AdCampaignStatsResponse getStats(UUID workspaceId, UUID campaignId);

    AdCampaignPerformanceResponse getPerformance(UUID workspaceId, UUID campaignId);

    AdEconomicsResponse simulate(UUID workspaceId, AdSimulationRequest request);
}
