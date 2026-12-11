package omniseller.omniseller_be.billing.controller;

import omniseller.omniseller_be.billing.dto.response.AiUsageResponse;
import omniseller.omniseller_be.billing.service.BillingService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.FeatureExempt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@FeatureExempt("Members who can ask AI must see how many questions are left, on every plan")
@RequestMapping("/api/workspaces/{workspaceId}/usage")
public class UsageController {

    private final BillingService billingService;

    public UsageController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/ai")
    public ApiResponse<AiUsageResponse> ai(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(billingService.getAiUsage(workspaceId));
    }
}
