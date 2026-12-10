package omniseller.omniseller_be.billing.service.implement;

import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.billing.entity.PaymentOrder;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.PaymentStatus;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.repository.PaymentOrderRepository;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.workspace.entity.Workspace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.FREE;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.PREMIUM;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.STANDARD;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.TODAY;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.subscription;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionLifecycleServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID MEMBERSHIP_ID = UUID.randomUUID();

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private PlanRepository planRepository;
    @Mock
    private PaymentOrderRepository paymentOrderRepository;
    @Mock
    private AuditService auditService;

    @Test
    void trialStartsOnTheConfiguredPlanForTheConfiguredDays() {
        when(planRepository.findByCode("standard")).thenReturn(Optional.of(STANDARD));

        service().startTrial(new Workspace());

        ArgumentCaptor<Subscription> saved = ArgumentCaptor.forClass(Subscription.class);
        verify(subscriptionRepository).save(saved.capture());
        assertEquals(SubscriptionStatus.TRIALING, saved.getValue().getStatus());
        assertEquals(STANDARD, saved.getValue().getPlan());
        assertEquals(TODAY.plusDays(14), saved.getValue().getCurrentPeriodEnd());
    }

    @Test
    void paidOrderActivatesThePlanOnceEvenWhenTheNoticeRepeats() {
        PaymentOrder order = order(699_000);
        Subscription subscription = subscription(STANDARD, SubscriptionStatus.TRIALING, LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 15));
        when(paymentOrderRepository.findByOrderCode(100001)).thenReturn(Optional.of(order));
        when(paymentOrderRepository.markPaid(eq(order.getId()), eq("FT1"), any(Instant.class))).thenReturn(1, 0);
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription));

        assertTrue(service().confirmPayment(100001, 699_000, "FT1"));
        assertFalse(service().confirmPayment(100001, 699_000, "FT1"));

        verify(subscriptionRepository, times(1)).save(subscription);
        verify(auditService, times(1)).logAction(eq(WORKSPACE_ID), eq(MEMBERSHIP_ID), eq(ActionType.PLAN), any(),
            any(), any(), any(), any());
        assertEquals(PREMIUM, subscription.getPlan());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
        assertEquals(TODAY, subscription.getCurrentPeriodStart());
        assertEquals(LocalDate.of(2027, 1, 15), subscription.getCurrentPeriodEnd());
    }

    @Test
    void underpaidOrUnknownNoticesChangeNothing() {
        when(paymentOrderRepository.findByOrderCode(100001)).thenReturn(Optional.of(order(699_000)));
        when(paymentOrderRepository.findByOrderCode(999)).thenReturn(Optional.empty());

        assertFalse(service().confirmPayment(100001, 600_000, "FT1"));
        assertFalse(service().confirmPayment(999, 699_000, "FT2"));

        verify(paymentOrderRepository, never()).markPaid(any(), any(), any());
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void endedPeriodEntersGraceAndAppliesTheScheduledDowngrade() {
        Subscription subscription = subscription(PREMIUM, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 11, 10),
            LocalDate.of(2026, 12, 10));
        subscription.setPendingPlan(STANDARD);
        subscription.setPendingBillingCycle(BillingCycle.MONTHLY);
        due(subscription);

        assertEquals(1, service().advance(TODAY));

        assertEquals(SubscriptionStatus.PAST_DUE, subscription.getStatus());
        assertEquals(STANDARD, subscription.getPlan());
        assertNull(subscription.getPendingPlan());
        assertEquals(LocalDate.of(2026, 12, 13), subscription.getGraceUntil());
    }

    @Test
    void graceOverMovesTheWorkspaceToFree() {
        Subscription subscription = subscription(PREMIUM, SubscriptionStatus.PAST_DUE, LocalDate.of(2026, 11, 7),
            LocalDate.of(2026, 12, 7));
        subscription.setGraceUntil(LocalDate.of(2026, 12, 10));
        due(subscription);

        service().advance(TODAY);

        assertEquals(FREE, subscription.getPlan());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
        assertEquals(TODAY.plusMonths(1), subscription.getCurrentPeriodEnd());
        assertNull(subscription.getGraceUntil());
    }

    @Test
    void periodThatEndedLongAgoSkipsStraightToFree() {
        Subscription subscription = subscription(PREMIUM, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 11, 1));
        due(subscription);

        service().advance(TODAY);

        assertEquals(FREE, subscription.getPlan());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
    }

    @Test
    void scheduledMoveToFreeHappensAtThePeriodEnd() {
        Subscription subscription = subscription(PREMIUM, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 11, 10),
            LocalDate.of(2026, 12, 10));
        subscription.setPendingPlan(FREE);
        due(subscription);

        service().advance(TODAY);

        assertEquals(FREE, subscription.getPlan());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
    }

    @Test
    void freePlanRollsItsPeriodForward() {
        Subscription subscription = subscription(FREE, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 10, 5),
            LocalDate.of(2026, 11, 5));
        when(subscriptionRepository.findDueForLifecycle(eq(TODAY), anyCollection(), eq(SubscriptionStatus.PAST_DUE),
            anyCollection())).thenReturn(List.of(subscription));
        when(planRepository.findByCode("free")).thenReturn(Optional.of(FREE));

        service().advance(TODAY);

        assertEquals(LocalDate.of(2026, 12, 5), subscription.getCurrentPeriodStart());
        assertEquals(LocalDate.of(2027, 1, 5), subscription.getCurrentPeriodEnd());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
    }

    @Test
    void endedTrialEntersGraceOnItsPlan() {
        Subscription subscription = subscription(STANDARD, SubscriptionStatus.TRIALING, LocalDate.of(2026, 11, 26),
            LocalDate.of(2026, 12, 10));
        due(subscription);

        service().advance(TODAY);

        assertEquals(SubscriptionStatus.PAST_DUE, subscription.getStatus());
        assertEquals(STANDARD, subscription.getPlan());
    }

    private void due(Subscription subscription) {
        when(subscriptionRepository.findDueForLifecycle(eq(TODAY), anyCollection(), eq(SubscriptionStatus.PAST_DUE),
            anyCollection())).thenReturn(List.of(subscription));
        when(planRepository.findByCode("free")).thenReturn(Optional.of(FREE));
    }

    private static PaymentOrder order(long amount) {
        PaymentOrder order = new PaymentOrder();
        order.setId(UUID.randomUUID());
        order.setWorkspaceId(WORKSPACE_ID);
        order.setPlan(PREMIUM);
        order.setBillingCycle(BillingCycle.MONTHLY);
        order.setAmount(amount);
        order.setCredit(0L);
        order.setBonusDays(0);
        order.setOrderCode(100001L);
        order.setStatus(PaymentStatus.PENDING);
        order.setCreatedBy(MEMBERSHIP_ID);
        return order;
    }

    private SubscriptionLifecycleServiceImpl service() {
        return new SubscriptionLifecycleServiceImpl(subscriptionRepository, planRepository, paymentOrderRepository,
            new PlanQuoteCalculatorImpl(BillingFixtures.properties()), auditService, BillingFixtures.properties(),
            BillingFixtures.CLOCK);
    }
}
