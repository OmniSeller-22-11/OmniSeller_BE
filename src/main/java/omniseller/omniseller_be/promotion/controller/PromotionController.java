package omniseller.omniseller_be.promotion.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.promotion.dto.request.PromotionRequest;
import omniseller.omniseller_be.promotion.dto.request.PromotionSimulationRequest;
import omniseller.omniseller_be.promotion.dto.response.PromotionSimulationResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionResponse;
import omniseller.omniseller_be.promotion.service.PromotionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("promotion")
@RequestMapping("/api/workspaces/{workspaceId}/promotions")
public class PromotionController {

    private final PromotionService promotionService;

    public PromotionController(PromotionService promotionService) {
        this.promotionService = promotionService;
    }

    @GetMapping
    public ApiResponse<List<PromotionResponse>> getByWorkspace(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(promotionService.getByWorkspace(workspaceId));
    }

    @GetMapping("/{promotionId}")
    public ApiResponse<PromotionResponse> getById(@PathVariable UUID workspaceId,
                                                   @PathVariable UUID promotionId) {
        return ApiResponse.ok(promotionService.getById(workspaceId, promotionId));
    }

    @GetMapping("/{promotionId}/simulation")
    public ApiResponse<PromotionSimulationResponse> simulateSaved(@PathVariable UUID workspaceId,
                                                                  @PathVariable UUID promotionId,
                                                                  @RequestParam(required = false) UUID shopId) {
        return ApiResponse.ok(promotionService.simulateSaved(workspaceId, promotionId, shopId));
    }

    @PostMapping("/simulate")
    public ApiResponse<PromotionSimulationResponse> simulate(@PathVariable UUID workspaceId,
                                                             @Valid @RequestBody PromotionSimulationRequest request) {
        return ApiResponse.ok(promotionService.simulate(workspaceId, request));
    }

    @PostMapping
    public ApiResponse<PromotionResponse> create(@PathVariable UUID workspaceId,
                                                   @Valid @RequestBody PromotionRequest request) {
        return ApiResponse.ok(promotionService.create(workspaceId, request));
    }
}
