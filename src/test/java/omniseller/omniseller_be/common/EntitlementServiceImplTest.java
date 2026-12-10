package omniseller.omniseller_be.common;

import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.service.EntitlementServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EntitlementServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final Plan STANDARD = plan("standard", 299_000, List.of("product"));
    private static final Plan PREMIUM = plan("premium", 699_000, List.of("product", "content_check", "pricing", "report"));
    private static final Plan HIGHCLASS = plan("highclass", 1_499_000, List.of("product", "content_check", "pricing", "report", "ads"));

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private PlanRepository planRepository;

    @Test
    void lockedFeatureNamesTheCheapestPlanThatHasIt() {
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription(STANDARD, SubscriptionStatus.ACTIVE)));
        when(planRepository.findAll()).thenReturn(List.of(HIGHCLASS, PREMIUM, STANDARD));

        FeatureLockedException locked = assertThrows(FeatureLockedException.class,
            () -> service().requireFeature(WORKSPACE_ID, "pricing"));

        assertEquals("pricing", locked.getFeature());
        assertEquals("premium", locked.getRequiredPlan());
    }

    @Test
    void featureInThePlanIsAllowed() {
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription(PREMIUM, SubscriptionStatus.ACTIVE)));
        when(planRepository.findAll()).thenReturn(List.of(STANDARD, PREMIUM, HIGHCLASS));

        assertDoesNotThrow(() -> service().requireFeature(WORKSPACE_ID, "pricing"));
    }

    @Test
    void expiredSubscriptionLocksEvenIncludedFeatures() {
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription(HIGHCLASS, SubscriptionStatus.EXPIRED)));
        when(planRepository.findAll()).thenReturn(List.of(STANDARD, PREMIUM, HIGHCLASS));

        FeatureLockedException locked = assertThrows(FeatureLockedException.class,
            () -> service().requireFeature(WORKSPACE_ID, "ads"));

        assertEquals("highclass", locked.getRequiredPlan());
    }

    @Test
    void gracePeriodKeepsFeaturesOpen() {
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription(PREMIUM, SubscriptionStatus.PAST_DUE)));
        when(planRepository.findAll()).thenReturn(List.of(STANDARD, PREMIUM, HIGHCLASS));

        assertDoesNotThrow(() -> service().requireFeature(WORKSPACE_ID, "pricing"));
    }

    @Test
    void shopLimitLocksAndSuggestsTheCheapestPlanWithRoom() {
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription(STANDARD, SubscriptionStatus.ACTIVE)));
        when(planRepository.findAll()).thenReturn(List.of(HIGHCLASS, PREMIUM, STANDARD));

        assertDoesNotThrow(() -> service().requireShopCapacity(WORKSPACE_ID, 1));
        FeatureLockedException locked = assertThrows(FeatureLockedException.class,
            () -> service().requireShopCapacity(WORKSPACE_ID, 2));

        assertEquals("shop_limit", locked.getFeature());
        assertEquals("premium", locked.getRequiredPlan());
    }

    @Test
    void unlimitedStaffNeverLocks() {
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription(HIGHCLASS, SubscriptionStatus.ACTIVE)));

        assertDoesNotThrow(() -> service().requireStaffCapacity(WORKSPACE_ID, 500));
    }

    @Test
    void staffLimitCountsStaffWithoutTheOwner() {
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription(STANDARD, SubscriptionStatus.ACTIVE)));
        when(planRepository.findAll()).thenReturn(List.of(STANDARD, PREMIUM, HIGHCLASS));

        assertDoesNotThrow(() -> service().requireStaffCapacity(WORKSPACE_ID, 0));
        FeatureLockedException locked = assertThrows(FeatureLockedException.class,
            () -> service().requireStaffCapacity(WORKSPACE_ID, 1));
        assertEquals("staff_limit", locked.getFeature());
        assertEquals("premium", locked.getRequiredPlan());
    }

    private EntitlementServiceImpl service() {
        return new EntitlementServiceImpl(subscriptionRepository, planRepository);
    }

    private static Subscription subscription(Plan plan, SubscriptionStatus status) {
        Subscription subscription = new Subscription();
        subscription.setPlan(plan);
        subscription.setStatus(status);
        return subscription;
    }

    private static Plan plan(String code, int price, List<String> features) {
        Plan plan = new Plan();
        plan.setCode(code);
        plan.setName(code);
        plan.setMaxShops((short) (price / 140_000));
        plan.setMaxStaff((short) (price >= 1_000_000 ? -1 : price / 230_000));
        plan.setPriceMonthly(price);
        plan.setFeatureFlags(features);
        return plan;
    }
}
