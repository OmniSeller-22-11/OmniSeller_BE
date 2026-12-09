package omniseller.omniseller_be.product.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.service.PricingService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiresFeature("pricing")
@RequestMapping("/api/workspaces/{workspaceId}/pricing")
public class PricingController {

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @PostMapping("/calculate")
    public ApiResponse<PricingResponse> calculate(@PathVariable UUID workspaceId,
                                                  @Valid @RequestBody PricingRequest request) {
        return ApiResponse.ok(pricingService.calculate(workspaceId, request));
    }
}
