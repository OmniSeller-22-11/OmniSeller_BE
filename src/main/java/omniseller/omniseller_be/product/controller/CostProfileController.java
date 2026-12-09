package omniseller.omniseller_be.product.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.product.dto.request.CostProfileRequest;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;
import omniseller.omniseller_be.product.service.CostProfileService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("pricing")
@RequestMapping("/api/workspaces/{workspaceId}/cost-profiles")
public class CostProfileController {

    private final CostProfileService costProfileService;

    public CostProfileController(CostProfileService costProfileService) {
        this.costProfileService = costProfileService;
    }

    @GetMapping
    public ApiResponse<List<CostProfileResponse>> getByWorkspace(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(costProfileService.getByWorkspace(workspaceId));
    }

    @GetMapping("/product/{productId}")
    public ApiResponse<List<CostProfileResponse>> getByProduct(@PathVariable UUID workspaceId,
                                                                @PathVariable UUID productId) {
        return ApiResponse.ok(costProfileService.getByProduct(workspaceId, productId));
    }

    @PostMapping
    public ApiResponse<CostProfileResponse> upsert(@PathVariable UUID workspaceId,
                                                     @Valid @RequestBody CostProfileRequest request) {
        return ApiResponse.ok(costProfileService.upsert(workspaceId, request));
    }
}
