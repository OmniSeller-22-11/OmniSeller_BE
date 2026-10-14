package omniseller.omniseller_be.billing.controller;

import omniseller.omniseller_be.billing.dto.request.ChangePlanRequest;
import omniseller.omniseller_be.billing.dto.response.PlanResponse;
import omniseller.omniseller_be.billing.dto.response.SubscriptionResponse;
import omniseller.omniseller_be.billing.service.BillingService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class BillingController {

    private final BillingService billingService;

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<PlanResponse>>> getAllPlans() {
        return ResponseEntity.ok(ApiResponse.ok(billingService.getAllPlans()));
    }

    @GetMapping("/workspaces/{workspaceId}/subscription")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> getCurrentSubscription(
            @PathVariable UUID workspaceId) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.getCurrentSubscription(workspaceId)));
    }

    @PutMapping("/workspaces/{workspaceId}/subscription/change-plan")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> changePlan(
            @PathVariable UUID workspaceId,
            @RequestBody ChangePlanRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.changePlan(workspaceId, request.planId())));
    }
}
