package omniseller.omniseller_be.billing.service.implement;

import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.entity.PaymentOrder;
import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.repository.PaymentOrderRepository;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.billing.service.PlanQuoteCalculator;
import omniseller.omniseller_be.billing.service.SubscriptionLifecycleService;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.workspace.entity.Workspace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SubscriptionLifecycleServiceImpl implements SubscriptionLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionLifecycleServiceImpl.class);
    private static final List<SubscriptionStatus> RUNNING = List.of(SubscriptionStatus.TRIALING, SubscriptionStatus.ACTIVE);
    private static final List<SubscriptionStatus> ENDED = List.of(SubscriptionStatus.EXPIRED, SubscriptionStatus.CANCELLED);

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final PaymentOrderRepository paymentOrderRepository;
    private final PlanQuoteCalculator calculator;
    private final AuditService auditService;
    private final BillingProperties properties;
    private final Clock clock;

    @Autowired
    public SubscriptionLifecycleServiceImpl(SubscriptionRepository subscriptionRepository,
                                            PlanRepository planRepository,
                                            PaymentOrderRepository paymentOrderRepository,
                                            PlanQuoteCalculator calculator,
                                            AuditService auditService,
                                            BillingProperties properties) {
        this(subscriptionRepository, planRepository, paymentOrderRepository, calculator, auditService, properties,
            Clock.systemUTC());
    }

    SubscriptionLifecycleServiceImpl(SubscriptionRepository subscriptionRepository,
                                     PlanRepository planRepository,
                                     PaymentOrderRepository paymentOrderRepository,
                                     PlanQuoteCalculator calculator,
                                     AuditService auditService,
                                     BillingProperties properties,
                                     Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.paymentOrderRepository = paymentOrderRepository;
        this.calculator = calculator;
        this.auditService = auditService;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void startTrial(Workspace workspace) {
        Plan plan = planRepository.findByCode(properties.trialPlanCode())
            .orElseThrow(() -> new NotFoundException("Trial plan not found"));
        LocalDate today = today();
        Subscription subscription = new Subscription();
        subscription.setWorkspace(workspace);
        subscription.setPlan(plan);
        subscription.setBillingCycle(BillingCycle.MONTHLY);
        subscription.setCurrentPeriodStart(today);
        subscription.setCurrentPeriodEnd(today.plusDays(properties.trialDays()));
        subscription.setStatus(SubscriptionStatus.TRIALING);
        subscription.setAiUsedCount(0);
        subscription.setAiQuotaResetDate(today.plusMonths(1));
        subscriptionRepository.save(subscription);
    }

    @Override
    @Transactional
    public boolean confirmPayment(long orderCode, long amountPaid, String reference) {
        PaymentOrder order = paymentOrderRepository.findByOrderCode(orderCode).orElse(null);
        if (order == null) {
            log.info("Payment notice for unknown order {}", orderCode);
            return false;
        }
        if (amountPaid < order.getAmount()) {
            log.warn("Order {} underpaid: {} of {}", orderCode, amountPaid, order.getAmount());
            return false;
        }
        Instant now = clock.instant();
        if (paymentOrderRepository.markPaid(order.getId(), reference, now) == 0) {
            return false;
        }
        Subscription subscription = subscriptionRepository.findByWorkspaceIdWithPlan(order.getWorkspaceId())
            .orElseThrow(() -> new NotFoundException("Subscription not found"));
        Map<String, Object> before = state(subscription);
        LocalDate today = today();
        boolean extend = calculator.extendsCurrentPeriod(subscription, order.getPlan(), order.getBillingCycle())
            && subscription.getCurrentPeriodEnd().isAfter(today);
        LocalDate base = extend ? subscription.getCurrentPeriodEnd() : today;
        if (!extend || subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            subscription.setCurrentPeriodStart(today);
        }
        subscription.setPlan(order.getPlan());
        subscription.setBillingCycle(order.getBillingCycle());
        subscription.setCurrentPeriodEnd(base.plusMonths(calculator.months(order.getBillingCycle()))
            .plusDays(order.getBonusDays()));
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setPendingPlan(null);
        subscription.setPendingBillingCycle(null);
        subscription.setGraceUntil(null);
        subscriptionRepository.save(subscription);
        if (order.getCreatedBy() != null) {
            auditService.logAction(order.getWorkspaceId(), order.getCreatedBy(), ActionType.PLAN, null,
                "Thanh toán gói " + order.getPlan().getName() + " (mã " + orderCode + ")", before,
                state(subscription), null);
        }
        return true;
    }

    @Override
    @Transactional
    public int advance(LocalDate today) {
        Plan free = null;
        int changed = 0;
        for (Subscription subscription : subscriptionRepository.findDueForLifecycle(today, RUNNING,
            SubscriptionStatus.PAST_DUE, ENDED)) {
            if (free == null) {
                free = freePlan();
            }
            if (step(subscription, today, free)) {
                subscriptionRepository.save(subscription);
                changed++;
            }
        }
        return changed;
    }

    @Override
    @Transactional
    public int expireStaleOrders() {
        Instant cutoff = clock.instant().minus(Duration.ofMinutes(properties.staleOrderGraceMinutes()));
        return paymentOrderRepository.expireStale(cutoff);
    }

    private boolean step(Subscription subscription, LocalDate today, Plan free) {
        SubscriptionStatus status = subscription.getStatus();
        if (status == SubscriptionStatus.TRIALING || status == SubscriptionStatus.ACTIVE) {
            if (subscription.getCurrentPeriodEnd().isAfter(today)) {
                return false;
            }
            if (isFree(subscription.getPlan())) {
                LocalDate end = subscription.getCurrentPeriodEnd();
                while (!end.isAfter(today)) {
                    end = end.plusMonths(1);
                }
                subscription.setCurrentPeriodStart(end.minusMonths(1));
                subscription.setCurrentPeriodEnd(end);
                return true;
            }
            Plan pending = subscription.getPendingPlan();
            if (pending != null && isFree(pending)) {
                switchToFree(subscription, today, free);
                return true;
            }
            if (pending != null) {
                subscription.setPlan(pending);
                subscription.setBillingCycle(subscription.getPendingBillingCycle() == null
                    ? subscription.getBillingCycle()
                    : subscription.getPendingBillingCycle());
            }
            subscription.setPendingPlan(null);
            subscription.setPendingBillingCycle(null);
            subscription.setStatus(SubscriptionStatus.PAST_DUE);
            subscription.setGraceUntil(subscription.getCurrentPeriodEnd().plusDays(properties.graceDays()));
            if (subscription.getGraceUntil().isAfter(today)) {
                return true;
            }
        }
        switchToFree(subscription, today, free);
        return true;
    }

    private void switchToFree(Subscription subscription, LocalDate today, Plan free) {
        log.info("Workspace subscription {} moved to {}", subscription.getId(), free.getCode());
        subscription.setPlan(free);
        subscription.setBillingCycle(BillingCycle.MONTHLY);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setCurrentPeriodStart(today);
        subscription.setCurrentPeriodEnd(today.plusMonths(1));
        subscription.setPendingPlan(null);
        subscription.setPendingBillingCycle(null);
        subscription.setGraceUntil(null);
    }

    private Plan freePlan() {
        return planRepository.findByCode(properties.freePlanCode())
            .orElseThrow(() -> new NotFoundException("Free plan not found"));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneId.of(properties.zone())));
    }

    private static boolean isFree(Plan plan) {
        return plan.getPriceMonthly() == null || plan.getPriceMonthly() <= 0;
    }

    static Map<String, Object> state(Subscription subscription) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("plan", subscription.getPlan().getCode());
        state.put("billingCycle", subscription.getBillingCycle().toJson());
        state.put("status", subscription.getStatus().toJson());
        state.put("periodEnd", String.valueOf(subscription.getCurrentPeriodEnd()));
        state.put("pendingPlan", subscription.getPendingPlan() == null ? null : subscription.getPendingPlan().getCode());
        return state;
    }
}
