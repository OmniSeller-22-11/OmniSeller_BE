package omniseller.omniseller_be.billing.service.implement;

import omniseller.omniseller_be.billing.dto.response.PlanResponse;
import omniseller.omniseller_be.billing.dto.response.SubscriptionResponse;
import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.billing.service.BillingService;
import omniseller.omniseller_be.common.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class BillingServiceImpl implements BillingService {

    private final PlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;

    public BillingServiceImpl(PlanRepository planRepository,
                              SubscriptionRepository subscriptionRepository) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
    }

    @Override
    public List<PlanResponse> getAllPlans() {
        return planRepository.findAll().stream()
            .map(this::toPlanResponse)
            .toList();
    }

    @Override
    public SubscriptionResponse getCurrentSubscription(UUID workspaceId) {
        Subscription sub = subscriptionRepository.findByWorkspaceIdWithPlan(workspaceId)
            .orElseThrow(() -> new NotFoundException("Subscription not found"));
        return toSubscriptionResponse(sub);
    }

    @Override
    @Transactional
    public SubscriptionResponse changePlan(UUID workspaceId, int planId) {
        Subscription sub = subscriptionRepository.findByWorkspaceId(workspaceId)
            .orElseThrow(() -> new NotFoundException("Subscription not found"));

        Plan newPlan = planRepository.findById((short) planId)
            .orElseThrow(() -> new NotFoundException("Plan not found"));

        sub.setPlan(newPlan);
        sub = subscriptionRepository.save(sub);
        return toSubscriptionResponse(sub);
    }

    private PlanResponse toPlanResponse(Plan plan) {
        return new PlanResponse(
            plan.getId(), plan.getCode(), plan.getName(), plan.getPriceMonthly(),
            plan.getMaxShops(), plan.getMaxStaff(), plan.getAiQuotaMonthly(),
            plan.getSyncIntervalMin(), plan.getFeatureFlags()
        );
    }

    private SubscriptionResponse toSubscriptionResponse(Subscription sub) {
        Plan plan = sub.getPlan();
        return new SubscriptionResponse(
            sub.getId(), plan.getCode(), plan.getName(), plan.getPriceMonthly(),
            sub.getBillingCycle().name().toLowerCase(), sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd(),
            sub.getStatus().name().toLowerCase(), sub.getAiUsedCount(), plan.getAiQuotaMonthly(),
            sub.getAiQuotaResetDate()
        );
    }
}
