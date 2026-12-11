package omniseller.omniseller_be.billing.service.implement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import omniseller.omniseller_be.billing.dto.payos.PaymentLink;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkState;
import omniseller.omniseller_be.billing.dto.payos.PaymentNotice;
import omniseller.omniseller_be.billing.dto.request.CheckoutRequest;
import omniseller.omniseller_be.billing.dto.response.CheckoutResponse;
import omniseller.omniseller_be.billing.entity.PaymentOrder;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.PaymentStatus;
import omniseller.omniseller_be.billing.enums.QuoteKind;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.repository.PaymentOrderRepository;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.billing.service.PaymentGateway;
import omniseller.omniseller_be.billing.service.SubscriptionLifecycleService;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.AuditRecorder;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.workspace.AccessFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.PREMIUM;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.STANDARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BillingServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID MEMBERSHIP_ID = UUID.randomUUID();

    @Mock
    private PlanRepository planRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private PaymentOrderRepository paymentOrderRepository;
    @Mock
    private SubscriptionLifecycleService lifecycleService;
    @Mock
    private PaymentGateway paymentGateway;
    @Mock
    private AuditRecorder auditRecorder;

    @AfterEach
    void clear() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void upgradeCreatesAPendingOrderAndReturnsTheCheckoutLink() {
        AccessFixtures.owner(WORKSPACE_ID, MEMBERSHIP_ID);
        active(STANDARD);
        when(planRepository.findById((short) 2)).thenReturn(Optional.of(PREMIUM));
        when(paymentGateway.configured()).thenReturn(true);
        when(paymentGateway.provider()).thenReturn("payos");
        when(paymentOrderRepository.nextOrderCode()).thenReturn(100001L);
        when(paymentGateway.createLink(any())).thenReturn(new PaymentLink("link-1", "https://pay.payos.vn/web/link-1"));
        when(paymentOrderRepository.save(any(PaymentOrder.class))).thenAnswer(call -> call.getArgument(0));

        CheckoutResponse response = service().checkout(WORKSPACE_ID, new CheckoutRequest(2, "monthly"));

        ArgumentCaptor<PaymentLinkRequest> link = ArgumentCaptor.forClass(PaymentLinkRequest.class);
        verify(paymentGateway).createLink(link.capture());
        ArgumentCaptor<PaymentOrder> saved = ArgumentCaptor.forClass(PaymentOrder.class);
        verify(paymentOrderRepository).save(saved.capture());
        assertEquals(QuoteKind.PAY, response.quote().kind());
        assertEquals("https://pay.payos.vn/web/link-1", response.checkoutUrl());
        assertEquals(100001L, response.orderCode());
        assertEquals("TT100001", link.getValue().description());
        assertEquals("http://localhost:3000/settings/plans", link.getValue().returnUrl());
        assertEquals(response.quote().amount(), link.getValue().amount());
        assertEquals(PaymentStatus.PENDING, saved.getValue().getStatus());
        assertEquals(MEMBERSHIP_ID, saved.getValue().getCreatedBy());
        assertEquals(BillingFixtures.CLOCK.instant().plusSeconds(1800), saved.getValue().getExpiresAt());
    }

    @Test
    void plansCarryTheYearlyPriceFromTheConfiguredMonths() {
        when(planRepository.findAll()).thenReturn(java.util.List.of(PREMIUM, STANDARD));

        var plans = service().getAllPlans();

        assertEquals(STANDARD.getCode(), plans.get(0).code());
        assertEquals((long) STANDARD.getPriceMonthly() * BillingFixtures.properties().yearlyMonths(),
            plans.get(0).priceYearly());
    }

    @Test
    void downgradeOnlySchedulesThePendingPlan() {
        AccessFixtures.owner(WORKSPACE_ID, MEMBERSHIP_ID);
        Subscription subscription = active(PREMIUM);
        when(planRepository.findById((short) 1)).thenReturn(Optional.of(STANDARD));

        CheckoutResponse response = service().checkout(WORKSPACE_ID, new CheckoutRequest(1, null));

        assertEquals(QuoteKind.SCHEDULE, response.quote().kind());
        assertEquals(STANDARD, subscription.getPendingPlan());
        assertEquals("standard", response.subscription().pendingPlanCode());
        verify(paymentGateway, never()).createLink(any());
        verify(auditRecorder).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void onlyTheOwnerCanCheckOut() {
        AccessFixtures.staff(WORKSPACE_ID, MEMBERSHIP_ID, Set.of(), Map.of());

        assertThrows(ForbiddenException.class,
            () -> service().checkout(WORKSPACE_ID, new CheckoutRequest(2, "monthly")));
        verify(paymentOrderRepository, never()).save(any());
    }

    @Test
    void unsupportedCycleIsRejected() {
        AccessFixtures.owner(WORKSPACE_ID, MEMBERSHIP_ID);
        active(STANDARD);
        when(planRepository.findById((short) 2)).thenReturn(Optional.of(PREMIUM));

        assertThrows(BadRequestException.class,
            () -> service().checkout(WORKSPACE_ID, new CheckoutRequest(2, "weekly")));
    }

    @Test
    void trialPlanCanOnlyChangeDuringTheTrial() {
        AccessFixtures.owner(WORKSPACE_ID, MEMBERSHIP_ID);
        Subscription subscription = active(STANDARD);
        when(planRepository.findById((short) 2)).thenReturn(Optional.of(PREMIUM));

        assertThrows(BadRequestException.class, () -> service().changeTrialPlan(WORKSPACE_ID, 2));

        subscription.setStatus(SubscriptionStatus.TRIALING);
        assertEquals("premium", service().changeTrialPlan(WORKSPACE_ID, 2).planCode());
    }

    @Test
    void verifiedSuccessfulWebhookConfirmsThePayment() {
        ObjectNode payload = new ObjectMapper().createObjectNode();
        when(paymentGateway.readWebhook(payload)).thenReturn(Optional.of(new PaymentNotice(100001, 699_000, "FT1", true)));

        service().handleWebhook(payload);

        verify(lifecycleService).confirmPayment(100001, 699_000, "FT1");
    }

    @Test
    void failedPaymentNoticeIsIgnored() {
        ObjectNode payload = new ObjectMapper().createObjectNode();
        when(paymentGateway.readWebhook(payload)).thenReturn(Optional.of(new PaymentNotice(100001, 699_000, "FT1", false)));

        service().handleWebhook(payload);

        verify(lifecycleService, never()).confirmPayment(100001, 699_000, "FT1");
    }

    @Test
    void pendingOrderIsReconciledWithTheGatewayWhenPolled() {
        PaymentOrder order = order(PaymentStatus.PENDING);
        PaymentOrder paid = order(PaymentStatus.PAID);
        when(paymentOrderRepository.findByOrderCode(100001)).thenReturn(Optional.of(order), Optional.of(paid));
        when(paymentGateway.configured()).thenReturn(true);
        when(paymentGateway.fetchState(100001)).thenReturn(new PaymentLinkState("PAID", 699_000, "FT9"));

        assertEquals("paid", service().getPaymentOrder(WORKSPACE_ID, 100001).status());
        verify(lifecycleService).confirmPayment(100001, 699_000, "FT9");
    }

    @Test
    void ordersOfAnotherWorkspaceAreNotVisible() {
        when(paymentOrderRepository.findByOrderCode(100001)).thenReturn(Optional.of(order(PaymentStatus.PAID)));

        assertThrows(NotFoundException.class, () -> service().getPaymentOrder(UUID.randomUUID(), 100001));
    }

    private Subscription active(omniseller.omniseller_be.billing.entity.Plan plan) {
        Subscription subscription = BillingFixtures.subscription(plan, SubscriptionStatus.ACTIVE,
            LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 25));
        when(subscriptionRepository.findByWorkspaceIdWithPlan(WORKSPACE_ID)).thenReturn(Optional.of(subscription));
        return subscription;
    }

    private static PaymentOrder order(PaymentStatus status) {
        PaymentOrder order = new PaymentOrder();
        order.setId(UUID.randomUUID());
        order.setWorkspaceId(WORKSPACE_ID);
        order.setPlan(PREMIUM);
        order.setBillingCycle(BillingCycle.MONTHLY);
        order.setAmount(699_000L);
        order.setCredit(0L);
        order.setBonusDays(0);
        order.setOrderCode(100001L);
        order.setStatus(status);
        return order;
    }

    private BillingServiceImpl service() {
        return new BillingServiceImpl(planRepository, subscriptionRepository, paymentOrderRepository,
            new PlanQuoteCalculatorImpl(BillingFixtures.properties()), lifecycleService, paymentGateway,
            new PermissionEvaluatorImpl(), auditRecorder, BillingFixtures.properties(), BillingFixtures.CLOCK);
    }
}
