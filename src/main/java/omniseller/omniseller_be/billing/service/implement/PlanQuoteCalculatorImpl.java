package omniseller.omniseller_be.billing.service.implement;

import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.dto.response.PlanQuote;
import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.QuoteKind;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.service.PlanQuoteCalculator;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

@Service
public class PlanQuoteCalculatorImpl implements PlanQuoteCalculator {

    private static final int YEAR_MONTHS = 12;

    private final BillingProperties properties;

    public PlanQuoteCalculatorImpl(BillingProperties properties) {
        this.properties = properties;
    }

    @Override
    public PlanQuote quote(Subscription current, Plan target, BillingCycle cycle, LocalDate today) {
        Plan plan = current.getPlan();
        long price = cyclePrice(target, cycle);
        if (free(target)) {
            if (free(plan)) {
                return quote(QuoteKind.NONE, target, cycle, 0, 0, 0, 0, today, current.getCurrentPeriodEnd());
            }
            if (running(current)) {
                return quote(QuoteKind.SCHEDULE, target, cycle, 0, 0, 0, 0, current.getCurrentPeriodEnd(), null);
            }
            return quote(QuoteKind.SWITCH_NOW, target, cycle, 0, 0, 0, 0, today, today.plusMonths(months(cycle)));
        }
        if (current.getStatus() == SubscriptionStatus.ACTIVE && !free(plan) && !sameTerms(current, target, cycle)
            && !upgrade(current, target, cycle)) {
            return quote(QuoteKind.SCHEDULE, target, cycle, price, 0, 0, 0, current.getCurrentPeriodEnd(), null);
        }
        long credit = upgradeCredit(current, target, cycle, today);
        long amount = Math.max(properties.minChargeAmount(), price - credit);
        long overpaid = Math.max(0, amount - (price - credit));
        LocalDate start = extendsCurrentPeriod(current, target, cycle) && current.getCurrentPeriodEnd().isAfter(today)
            ? current.getCurrentPeriodEnd()
            : today;
        LocalDate baseEnd = start.plusMonths(months(cycle));
        int bonusDays = price <= 0 ? 0
            : (int) (overpaid * ChronoUnit.DAYS.between(start, baseEnd) / price);
        return quote(QuoteKind.PAY, target, cycle, price, credit, amount, bonusDays, today,
            baseEnd.plusDays(bonusDays));
    }

    @Override
    public long cyclePrice(Plan plan, BillingCycle cycle) {
        long monthly = plan.getPriceMonthly();
        return cycle == BillingCycle.YEARLY ? monthly * properties.yearlyMonths() : monthly;
    }

    @Override
    public int months(BillingCycle cycle) {
        return cycle == BillingCycle.YEARLY ? YEAR_MONTHS : 1;
    }

    @Override
    public boolean extendsCurrentPeriod(Subscription current, Plan target, BillingCycle cycle) {
        return current.getStatus() == SubscriptionStatus.TRIALING
            || current.getStatus() == SubscriptionStatus.ACTIVE && sameTerms(current, target, cycle);
    }

    private long upgradeCredit(Subscription current, Plan target, BillingCycle cycle, LocalDate today) {
        if (current.getStatus() != SubscriptionStatus.ACTIVE || free(current.getPlan())
            || sameTerms(current, target, cycle)) {
            return 0;
        }
        LocalDate start = current.getCurrentPeriodStart();
        LocalDate end = current.getCurrentPeriodEnd();
        long periodDays = ChronoUnit.DAYS.between(start, end);
        long remaining = Math.min(periodDays, Math.max(0, ChronoUnit.DAYS.between(today, end)));
        if (periodDays <= 0 || remaining <= 0) {
            return 0;
        }
        return cyclePrice(current.getPlan(), current.getBillingCycle()) * remaining / periodDays;
    }

    private boolean upgrade(Subscription current, Plan target, BillingCycle cycle) {
        int currentPrice = current.getPlan().getPriceMonthly();
        int targetPrice = target.getPriceMonthly();
        if (targetPrice != currentPrice) {
            return targetPrice > currentPrice;
        }
        return months(cycle) > months(current.getBillingCycle());
    }

    private static boolean sameTerms(Subscription current, Plan target, BillingCycle cycle) {
        return Objects.equals(current.getPlan().getId(), target.getId()) && current.getBillingCycle() == cycle;
    }

    private static boolean running(Subscription current) {
        return current.getStatus() == SubscriptionStatus.ACTIVE || current.getStatus() == SubscriptionStatus.TRIALING;
    }

    private static boolean free(Plan plan) {
        return plan.getPriceMonthly() == null || plan.getPriceMonthly() <= 0;
    }

    private static PlanQuote quote(QuoteKind kind, Plan target, BillingCycle cycle, long price, long credit,
                                   long amount, int bonusDays, LocalDate effectiveDate, LocalDate periodEnd) {
        return new PlanQuote(kind, target.getId(), target.getCode(), target.getName(), cycle, price, credit, amount,
            bonusDays, effectiveDate, periodEnd);
    }
}
