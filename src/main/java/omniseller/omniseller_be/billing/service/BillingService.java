package omniseller.omniseller_be.billing.service;

import omniseller.omniseller_be.billing.dto.response.PlanResponse;
import omniseller.omniseller_be.billing.dto.response.SubscriptionResponse;

import java.util.List;
import java.util.UUID;

public interface BillingService {

    List<PlanResponse> getAllPlans();

    SubscriptionResponse getCurrentSubscription(UUID workspaceId);

    SubscriptionResponse changePlan(UUID workspaceId, int planId);
}
