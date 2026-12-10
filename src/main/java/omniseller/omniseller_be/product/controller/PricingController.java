package omniseller.omniseller_be.product.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.dto.response.ProductProfitReport;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProductProfitService;
import org.springframework.web.bind.annotation.GetMapping;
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
    private final ProductProfitService productProfitService;

    public PricingController(PricingService pricingService, ProductProfitService productProfitService) {
        this.pricingService = pricingService;
        this.productProfitService = productProfitService;
    }

    @GetMapping("/products")
    public ApiResponse<ProductProfitReport> products(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(productProfitService.report(workspaceId));
    }

    @PostMapping("/calculate")
    public ApiResponse<PricingResponse> calculate(@PathVariable UUID workspaceId,
                                                  @Valid @RequestBody PricingRequest request) {
        return ApiResponse.ok(pricingService.calculate(workspaceId, request));
    }
}
