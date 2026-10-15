package omniseller.omniseller_be.ads.service;

import omniseller.omniseller_be.ads.dto.request.AdCampaignRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;

import java.util.List;
import java.util.UUID;

public interface AdCampaignService {

    List<AdCampaignResponse> getByWorkspace(UUID workspaceId);

    AdCampaignResponse create(UUID workspaceId, AdCampaignRequest request);

    AdCampaignResponse getById(UUID workspaceId, UUID campaignId);
}
