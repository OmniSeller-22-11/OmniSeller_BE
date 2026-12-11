package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.common.exception.FeatureNotAvailableException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.exception.QuotaExceededException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class FeatureGateServiceImpl implements FeatureGateService {

    private final SubscriptionRepository subscriptionRepository;

    public FeatureGateServiceImpl(SubscriptionRepository subscriptionRepository) {
        this.subscriptionRepository = subscriptionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public void requireFeature(UUID workspaceId, String featureCode) {
        if (!hasFeature(workspaceId, featureCode)) {
            throw new FeatureNotAvailableException("Feature '" + featureCode + "' is not available in your plan");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasFeature(UUID workspaceId, String featureCode) {
        Subscription subscription = getSubscription(workspaceId);
        Plan plan = subscription.getPlan();
        return plan.getFeatureFlags() != null && plan.getFeatureFlags().contains(featureCode);
    }

    @Override
    @Transactional(readOnly = true)
    public int getRemainingAiQuota(UUID workspaceId) {
        Subscription subscription = getSubscription(workspaceId);
        Plan plan = subscription.getPlan();
        boolean periodOpen = subscription.getAiQuotaResetDate().isAfter(LocalDate.now());
        int used = periodOpen ? subscription.getAiUsedCount() : 0;
        return plan.getAiQuotaMonthly() - used;
    }

    @Override
    @Transactional
    public void consumeAiQuota(UUID workspaceId) {
        if (subscriptionRepository.consumeAiQuota(workspaceId) == 1) {
            return;
        }
        getSubscription(workspaceId);
        throw new QuotaExceededException("AI quota exceeded for this billing period");
    }

    @Override
    @Transactional
    public void refundAiQuota(UUID workspaceId) {
        subscriptionRepository.refundAiQuota(workspaceId);
    }

    private Subscription getSubscription(UUID workspaceId) {
        return subscriptionRepository.findByWorkspaceId(workspaceId)
            .orElseThrow(() -> new NotFoundException("No subscription found for workspace"));
    }
}
