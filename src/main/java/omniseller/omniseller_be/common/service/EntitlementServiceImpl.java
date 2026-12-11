package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToIntFunction;

@Service
public class EntitlementServiceImpl implements EntitlementService {

    private static final String SHOP_LIMIT = "shop_limit";
    private static final String STAFF_LIMIT = "staff_limit";
    private static final int UNLIMITED = -1;

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;

    public EntitlementServiceImpl(SubscriptionRepository subscriptionRepository, PlanRepository planRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public void requireFeature(UUID workspaceId, String featureCode) {
        Subscription subscription = subscription(workspaceId);
        String requiredPlan = minimumPlanFor(featureCode).orElse(null);
        if (!subscription.getStatus().usable()) {
            throw new FeatureLockedException(featureCode, requiredPlan,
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

    @Override
    @Transactional(readOnly = true)
    public void requireShopCapacity(UUID workspaceId, long currentShops) {
        Plan plan = subscription(workspaceId).getPlan();
        if (fits(plan.getMaxShops(), currentShops)) {
            return;
        }
        throw new FeatureLockedException(SHOP_LIMIT, nextPlan(currentShops, Plan::getMaxShops).orElse(null),
            "Đã đạt giới hạn " + plan.getMaxShops() + " gian hàng của gói " + plan.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public void requireStaffCapacity(UUID workspaceId, long currentStaff) {
        Plan plan = subscription(workspaceId).getPlan();
        if (fits(plan.getMaxStaff(), currentStaff)) {
            return;
        }
        throw new FeatureLockedException(STAFF_LIMIT, nextPlan(currentStaff, Plan::getMaxStaff).orElse(null),
            "Đã đạt giới hạn " + plan.getMaxStaff() + " tài khoản nhân viên của gói " + plan.getName());
    }

    private Optional<String> nextPlan(long current, ToIntFunction<Plan> limit) {
        return planRepository.findAll().stream()
            .filter(plan -> fits(limit.applyAsInt(plan), current))
            .min(Comparator.comparing(Plan::getPriceMonthly))
            .map(Plan::getCode);
    }

    private Subscription subscription(UUID workspaceId) {
        return subscriptionRepository.findByWorkspaceIdWithPlan(workspaceId)
            .orElseThrow(() -> new NotFoundException("No subscription found for workspace"));
    }

    private static boolean fits(Number limit, long current) {
        return limit != null && (limit.intValue() == UNLIMITED || current < limit.intValue());
    }
}
