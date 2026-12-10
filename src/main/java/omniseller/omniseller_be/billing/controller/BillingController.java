package omniseller.omniseller_be.billing.controller;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import omniseller.omniseller_be.billing.dto.request.ChangePlanRequest;
import omniseller.omniseller_be.billing.dto.request.CheckoutRequest;
import omniseller.omniseller_be.billing.dto.response.CheckoutResponse;
import omniseller.omniseller_be.billing.dto.response.PaymentOrderResponse;
import omniseller.omniseller_be.billing.dto.response.PlanQuote;
import omniseller.omniseller_be.billing.dto.response.PlanResponse;
import omniseller.omniseller_be.billing.dto.response.SubscriptionResponse;
import omniseller.omniseller_be.billing.service.BillingService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.FeatureExempt;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@FeatureExempt("Billing must stay reachable so a locked or expired workspace can pay")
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
    public ResponseEntity<ApiResponse<SubscriptionResponse>> changeTrialPlan(
            @PathVariable UUID workspaceId,
            @RequestBody ChangePlanRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.changeTrialPlan(workspaceId, request.planId())));
    }

    @GetMapping("/workspaces/{workspaceId}/billing/quote")
    public ResponseEntity<ApiResponse<PlanQuote>> quote(@PathVariable UUID workspaceId,
                                                        @RequestParam int planId,
                                                        @RequestParam(required = false) String billingCycle) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.quote(workspaceId, planId, billingCycle)));
    }

    @PostMapping("/workspaces/{workspaceId}/billing/checkout")
    public ResponseEntity<ApiResponse<CheckoutResponse>> checkout(@PathVariable UUID workspaceId,
                                                                  @Valid @RequestBody CheckoutRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.checkout(workspaceId, request)));
    }

    @DeleteMapping("/workspaces/{workspaceId}/billing/pending-change")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> cancelPendingChange(@PathVariable UUID workspaceId) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.cancelPendingChange(workspaceId)));
    }

    @GetMapping("/workspaces/{workspaceId}/billing/orders/{orderCode}")
    public ResponseEntity<ApiResponse<PaymentOrderResponse>> getPaymentOrder(@PathVariable UUID workspaceId,
                                                                             @PathVariable long orderCode) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.getPaymentOrder(workspaceId, orderCode)));
    }

    @PostMapping("/billing/payos/webhook")
    public ResponseEntity<Map<String, Object>> payosWebhook(@RequestBody JsonNode payload) {
        billingService.handleWebhook(payload);
        return ResponseEntity.ok(Map.of("success", true));
    }
}
