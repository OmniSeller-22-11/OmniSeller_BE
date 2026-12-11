package omniseller.omniseller_be.billing.service;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.billing.dto.request.CheckoutRequest;
import omniseller.omniseller_be.billing.dto.response.AiUsageResponse;
import omniseller.omniseller_be.billing.dto.response.CheckoutResponse;
import omniseller.omniseller_be.billing.dto.response.PaymentOrderResponse;
import omniseller.omniseller_be.billing.dto.response.PlanQuote;
import omniseller.omniseller_be.billing.dto.response.PlanResponse;
import omniseller.omniseller_be.billing.dto.response.SubscriptionResponse;

import java.util.List;
import java.util.UUID;

public interface BillingService {

    List<PlanResponse> getAllPlans();

    SubscriptionResponse getCurrentSubscription(UUID workspaceId);

    AiUsageResponse getAiUsage(UUID workspaceId);

    SubscriptionResponse changeTrialPlan(UUID workspaceId, int planId);

    PlanQuote quote(UUID workspaceId, int planId, String billingCycle);

    CheckoutResponse checkout(UUID workspaceId, CheckoutRequest request);

    SubscriptionResponse cancelPendingChange(UUID workspaceId);

    PaymentOrderResponse getPaymentOrder(UUID workspaceId, long orderCode);

    void handleWebhook(JsonNode payload);
}
