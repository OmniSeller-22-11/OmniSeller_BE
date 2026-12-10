package omniseller.omniseller_be.ads.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.ads.dto.request.AdCampaignRequest;
import omniseller.omniseller_be.ads.dto.request.AdSimulationRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignPerformanceResponse;
import omniseller.omniseller_be.ads.dto.response.AdEconomicsResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("ads")
@RequestMapping("/api/workspaces/{workspaceId}/ad-campaigns")
public class AdCampaignController {

    private final AdCampaignService adCampaignService;

    public AdCampaignController(AdCampaignService adCampaignService) {
        this.adCampaignService = adCampaignService;
    }

    @GetMapping
    public ApiResponse<List<AdCampaignResponse>> getByWorkspace(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(adCampaignService.getByWorkspace(workspaceId));
    }

    @GetMapping("/{campaignId}")
    public ApiResponse<AdCampaignResponse> getById(@PathVariable UUID workspaceId,
                                                    @PathVariable UUID campaignId) {
        return ApiResponse.ok(adCampaignService.getById(workspaceId, campaignId));
    }

    @GetMapping("/{campaignId}/performance")
    public ApiResponse<AdCampaignPerformanceResponse> getPerformance(@PathVariable UUID workspaceId,
                                                                     @PathVariable UUID campaignId) {
        return ApiResponse.ok(adCampaignService.getPerformance(workspaceId, campaignId));
    }

    @PostMapping("/simulate")
    public ApiResponse<AdEconomicsResponse> simulate(@PathVariable UUID workspaceId,
                                                     @Valid @RequestBody AdSimulationRequest request) {
        return ApiResponse.ok(adCampaignService.simulate(workspaceId, request));
    }

    @PostMapping
    public ApiResponse<AdCampaignResponse> create(@PathVariable UUID workspaceId,
                                                    @Valid @RequestBody AdCampaignRequest request) {
        return ApiResponse.ok(adCampaignService.create(workspaceId, request));
    }
}
