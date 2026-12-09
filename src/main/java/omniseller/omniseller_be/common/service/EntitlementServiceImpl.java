package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

@Service
public class EntitlementServiceImpl implements EntitlementService {

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;

    public EntitlementServiceImpl(SubscriptionRepository subscriptionRepository, PlanRepository planRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public void requireFeature(UUID workspaceId, String featureCode) {
        Subscription subscription = subscriptionRepository.findByWorkspaceIdWithPlan(workspaceId)
            .orElseThrow(() -> new NotFoundException("No subscription found for workspace"));
        String requiredPlan = minimumPlanFor(featureCode).orElse(null);
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new FeatureLockedException(featureCode, subscription.getPlan().getCode(),
                "Gói dịch vụ đã hết hạn, vui lòng gia hạn để dùng tính năng này");
        }
        Plan plan = subscription.getPlan();
        if (plan.getFeatureFlags() == null || !plan.getFeatureFlags().contains(featureCode)) {
            throw new FeatureLockedException(featureCode, requiredPlan,
                "Tính năng này cần nâng cấp gói" + (requiredPlan == null ? "" : " " + requiredPlan));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> minimumPlanFor(String featureCode) {
        return planRepository.findAll().stream()
            .filter(plan -> plan.getFeatureFlags() != null && plan.getFeatureFlags().contains(featureCode))
            .min(Comparator.comparing(Plan::getPriceMonthly))
            .map(Plan::getCode);
    }
}
