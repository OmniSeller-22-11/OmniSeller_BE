package omniseller.omniseller_be.billing.service.implement;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.dto.payos.PaymentLink;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkState;
import omniseller.omniseller_be.billing.dto.request.CheckoutRequest;
import omniseller.omniseller_be.billing.dto.response.AiUsageResponse;
import omniseller.omniseller_be.billing.dto.response.CheckoutResponse;
import omniseller.omniseller_be.billing.dto.response.PaymentOrderResponse;
import omniseller.omniseller_be.billing.dto.response.PlanQuote;
import omniseller.omniseller_be.billing.dto.response.PlanResponse;
import omniseller.omniseller_be.billing.dto.response.SubscriptionResponse;
import omniseller.omniseller_be.billing.entity.PaymentOrder;
import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.PaymentStatus;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.repository.PaymentOrderRepository;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.billing.service.BillingService;
import omniseller.omniseller_be.billing.service.PaymentGateway;
import omniseller.omniseller_be.billing.service.PlanQuoteCalculator;
import omniseller.omniseller_be.billing.service.SubscriptionLifecycleService;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.exception.ServiceUnavailableException;
import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.service.AuditRecorder;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class BillingServiceImpl implements BillingService {

    private static final String OWNER_ONLY = "Chỉ chủ workspace được đổi gói và thanh toán";
    private static final String SUBSCRIPTION_NOT_FOUND = "Subscription not found";
    private static final String PLAN_NOT_FOUND = "Plan not found";

    private final PlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentOrderRepository paymentOrderRepository;
    private final PlanQuoteCalculator calculator;
    private final SubscriptionLifecycleService lifecycleService;
    private final PaymentGateway paymentGateway;
    private final PermissionEvaluator permissionEvaluator;
    private final AuditRecorder auditRecorder;
    private final BillingProperties properties;
    private final Clock clock;

    @Autowired
    public BillingServiceImpl(PlanRepository planRepository,
                              SubscriptionRepository subscriptionRepository,
                              PaymentOrderRepository paymentOrderRepository,
                              PlanQuoteCalculator calculator,
                              SubscriptionLifecycleService lifecycleService,
                              PaymentGateway paymentGateway,
                              PermissionEvaluator permissionEvaluator,
                              AuditRecorder auditRecorder,
                              BillingProperties properties) {
        this(planRepository, subscriptionRepository, paymentOrderRepository, calculator, lifecycleService,
            paymentGateway, permissionEvaluator, auditRecorder, properties, Clock.systemUTC());
    }

    BillingServiceImpl(PlanRepository planRepository,
                       SubscriptionRepository subscriptionRepository,
                       PaymentOrderRepository paymentOrderRepository,
                       PlanQuoteCalculator calculator,
                       SubscriptionLifecycleService lifecycleService,
                       PaymentGateway paymentGateway,
                       PermissionEvaluator permissionEvaluator,
                       AuditRecorder auditRecorder,
                       BillingProperties properties,
                       Clock clock) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.paymentOrderRepository = paymentOrderRepository;
        this.calculator = calculator;
        this.lifecycleService = lifecycleService;
        this.paymentGateway = paymentGateway;
        this.permissionEvaluator = permissionEvaluator;
        this.auditRecorder = auditRecorder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> getAllPlans() {
        return planRepository.findAll().stream()
            .sorted(Comparator.comparing(Plan::getPriceMonthly))
            .map(this::toPlanResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionResponse getCurrentSubscription(UUID workspaceId) {
        return toSubscriptionResponse(subscription(workspaceId));
    }

    @Override
    @Transactional(readOnly = true)
    public AiUsageResponse getAiUsage(UUID workspaceId) {
        SubscriptionResponse current = getCurrentSubscription(workspaceId);
        return new AiUsageResponse(current.aiUsedCount(), current.aiQuotaMonthly(), current.aiQuotaResetDate());
    }

    @Override
    @Transactional
    public SubscriptionResponse changeTrialPlan(UUID workspaceId, int planId) {
        requireOwner();
        Subscription subscription = subscription(workspaceId);
        Plan target = plan(planId);
        if (Objects.equals(subscription.getPlan().getId(), target.getId())) {
            return toSubscriptionResponse(subscription);
        }
        if (subscription.getStatus() != SubscriptionStatus.TRIALING) {
            throw new BadRequestException("Đổi gói cần thanh toán, mở Cài đặt > Gói dịch vụ");
        }
        if (target.getPriceMonthly() <= 0) {
            throw new BadRequestException("Dùng thử chỉ áp dụng cho gói trả phí");
        }
        Map<String, Object> before = SubscriptionLifecycleServiceImpl.state(subscription);
        subscription.setPlan(target);
        subscriptionRepository.save(subscription);
        auditRecorder.record(workspaceId, ActionType.PLAN, null, "Đổi gói dùng thử sang " + target.getName(), before,
            SubscriptionLifecycleServiceImpl.state(subscription));
        return toSubscriptionResponse(subscription);
    }

    @Override
    @Transactional(readOnly = true)
    public PlanQuote quote(UUID workspaceId, int planId, String billingCycle) {
        return calculator.quote(subscription(workspaceId), plan(planId), cycle(billingCycle), today());
    }

    @Override
    @Transactional
    public CheckoutResponse checkout(UUID workspaceId, CheckoutRequest request) {
        requireOwner();
        Subscription subscription = subscription(workspaceId);
        Plan target = plan(request.planId());
        BillingCycle cycle = cycle(request.billingCycle());
        PlanQuote quote = calculator.quote(subscription, target, cycle, today());
        Map<String, Object> before = SubscriptionLifecycleServiceImpl.state(subscription);
        switch (quote.kind()) {
            case NONE -> throw new BadRequestException("Bạn đang dùng gói này");
            case SCHEDULE -> {
                subscription.setPendingPlan(target);
                subscription.setPendingBillingCycle(cycle);
                subscriptionRepository.save(subscription);
                auditRecorder.record(workspaceId, ActionType.PLAN, null,
                    "Hẹn chuyển về gói " + target.getName() + " từ " + quote.effectiveDate(), before,
                    SubscriptionLifecycleServiceImpl.state(subscription));
                return new CheckoutResponse(quote, null, null, toSubscriptionResponse(subscription));
            }
            case SWITCH_NOW -> {
                LocalDate today = today();
                subscription.setPlan(target);
                subscription.setBillingCycle(cycle);
                subscription.setStatus(SubscriptionStatus.ACTIVE);
                subscription.setCurrentPeriodStart(today);
                subscription.setCurrentPeriodEnd(today.plusMonths(calculator.months(cycle)));
                subscription.setPendingPlan(null);
                subscription.setPendingBillingCycle(null);
                subscription.setGraceUntil(null);
                subscriptionRepository.save(subscription);
                auditRecorder.record(workspaceId, ActionType.PLAN, null, "Chuyển sang gói " + target.getName(),
                    before, SubscriptionLifecycleServiceImpl.state(subscription));
                return new CheckoutResponse(quote, null, null, toSubscriptionResponse(subscription));
            }
            default -> {
                PaymentOrder order = createOrder(workspaceId, target, cycle, quote);
                return new CheckoutResponse(quote, order.getOrderCode(), order.getCheckoutUrl(),
                    toSubscriptionResponse(subscription));
            }
        }
    }

    @Override
    @Transactional
    public SubscriptionResponse cancelPendingChange(UUID workspaceId) {
        requireOwner();
        Subscription subscription = subscription(workspaceId);
        if (subscription.getPendingPlan() == null) {
            return toSubscriptionResponse(subscription);
        }
        Map<String, Object> before = SubscriptionLifecycleServiceImpl.state(subscription);
        subscription.setPendingPlan(null);
        subscription.setPendingBillingCycle(null);
        subscriptionRepository.save(subscription);
        auditRecorder.record(workspaceId, ActionType.PLAN, null, "Huỷ hẹn đổi gói", before,
            SubscriptionLifecycleServiceImpl.state(subscription));
        return toSubscriptionResponse(subscription);
    }

    @Override
    public PaymentOrderResponse getPaymentOrder(UUID workspaceId, long orderCode) {
        PaymentOrder order = order(workspaceId, orderCode);
        if (order.getStatus() == PaymentStatus.PENDING && paymentGateway.configured()) {
            reconcile(order);
            order = order(workspaceId, orderCode);
        }
        return toOrderResponse(order);
    }

    @Override
    public void handleWebhook(JsonNode payload) {
        paymentGateway.readWebhook(payload)
            .filter(notice -> notice.success())
            .ifPresent(notice -> lifecycleService.confirmPayment(notice.orderCode(), notice.amount(),
                notice.reference()));
    }

    private void reconcile(PaymentOrder order) {
        PaymentLinkState state;
        try {
            state = paymentGateway.fetchState(order.getOrderCode());
        } catch (ServiceUnavailableException e) {
            return;
        }
        if (state.paid()) {
            lifecycleService.confirmPayment(order.getOrderCode(), state.amountPaid(), state.reference());
        } else if (state.closed()) {
            paymentOrderRepository.close(order.getId(), state.status().toLowerCase(Locale.ROOT));
        }
    }

    private PaymentOrder createOrder(UUID workspaceId, Plan target, BillingCycle cycle, PlanQuote quote) {
        if (!paymentGateway.configured()) {
            throw new ServiceUnavailableException("Chưa cấu hình cổng thanh toán, liên hệ 22.11 để nâng gói");
        }
        Instant now = clock.instant();
        PaymentOrder order = new PaymentOrder();
        order.setWorkspaceId(workspaceId);
        order.setPlan(target);
        order.setBillingCycle(cycle);
        order.setAmount(quote.amount());
        order.setCredit(quote.credit());
        order.setBonusDays(quote.bonusDays());
        order.setOrderCode(paymentOrderRepository.nextOrderCode());
        order.setProvider(paymentGateway.provider());
        order.setStatus(PaymentStatus.PENDING);
        order.setCreatedBy(permissionEvaluator.current().map(WorkspaceAccess::membershipId).orElse(null));
        order.setCreatedAt(now);
        order.setExpiresAt(now.plus(Duration.ofMinutes(properties.paymentLinkTtlMinutes())));
        String returnUrl = properties.frontendUrl() + properties.returnPath();
        PaymentLink link = paymentGateway.createLink(new PaymentLinkRequest(order.getOrderCode(), order.getAmount(),
            description(order.getOrderCode()), "Gói " + target.getName(), returnUrl, returnUrl, order.getExpiresAt()));
        order.setProviderLinkId(link.linkId());
        order.setCheckoutUrl(link.checkoutUrl());
        return paymentOrderRepository.save(order);
    }

    private String description(long orderCode) {
        BillingProperties.Payos payos = properties.payos();
        String text = (payos.descriptionPrefix() == null ? "" : payos.descriptionPrefix()) + orderCode;
        return text.length() > payos.descriptionMaxLength() ? text.substring(0, payos.descriptionMaxLength()) : text;
    }

    private void requireOwner() {
        if (!permissionEvaluator.current().map(WorkspaceAccess::owner).orElse(true)) {
            throw new ForbiddenException(OWNER_ONLY);
        }
    }

    private Subscription subscription(UUID workspaceId) {
        return subscriptionRepository.findByWorkspaceIdWithPlan(workspaceId)
            .orElseThrow(() -> new NotFoundException(SUBSCRIPTION_NOT_FOUND));
    }

    private Plan plan(int planId) {
        return planRepository.findById((short) planId)
            .orElseThrow(() -> new NotFoundException(PLAN_NOT_FOUND));
    }

    private PaymentOrder order(UUID workspaceId, long orderCode) {
        return paymentOrderRepository.findByOrderCode(orderCode)
            .filter(order -> order.getWorkspaceId().equals(workspaceId))
            .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn thanh toán"));
    }

    private BillingCycle cycle(String value) {
        String code = value == null || value.isBlank() ? BillingCycle.MONTHLY.toJson() : value.trim().toLowerCase(Locale.ROOT);
        if (!properties.allowedCycles().contains(code)) {
            throw new BadRequestException("Chu kỳ thanh toán không hỗ trợ: " + code);
        }
        return BillingCycle.valueOf(code.toUpperCase(Locale.ROOT));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneId.of(properties.zone())));
    }

    private PlanResponse toPlanResponse(Plan plan) {
        return new PlanResponse(
            plan.getId(), plan.getCode(), plan.getName(), plan.getPriceMonthly(),
            plan.getMaxShops(), plan.getMaxStaff(), plan.getAiQuotaMonthly(),
            plan.getSyncIntervalMin(), plan.getFeatureFlags(), calculator.cyclePrice(plan, BillingCycle.YEARLY)
        );
    }

    private SubscriptionResponse toSubscriptionResponse(Subscription sub) {
        Plan plan = sub.getPlan();
        Plan pending = sub.getPendingPlan();
        return new SubscriptionResponse(
            sub.getId(), plan.getCode(), plan.getName(), plan.getPriceMonthly(),
            sub.getBillingCycle().toJson(), sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd(),
            sub.getStatus().toJson(), sub.getAiUsedCount(), plan.getAiQuotaMonthly(),
            sub.getAiQuotaResetDate(),
            pending == null ? null : pending.getCode(), pending == null ? null : pending.getName(),
            sub.getPendingBillingCycle() == null ? null : sub.getPendingBillingCycle().toJson(),
            sub.getGraceUntil()
        );
    }

    private static PaymentOrderResponse toOrderResponse(PaymentOrder order) {
        return new PaymentOrderResponse(order.getOrderCode(), order.getStatus().toJson(), order.getPlan().getCode(),
            order.getPlan().getName(), order.getBillingCycle().toJson(), order.getAmount(), order.getCredit(),
            order.getCreatedAt(), order.getPaidAt());
    }
}
