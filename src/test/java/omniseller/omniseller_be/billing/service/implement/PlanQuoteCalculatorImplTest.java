package omniseller.omniseller_be.billing.service.implement;

import omniseller.omniseller_be.billing.dto.response.PlanQuote;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.QuoteKind;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.FREE;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.HIGHCLASS;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.PREMIUM;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.STANDARD;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.TODAY;
import static omniseller.omniseller_be.billing.service.implement.BillingFixtures.subscription;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PlanQuoteCalculatorImplTest {

    private final PlanQuoteCalculatorImpl calculator = new PlanQuoteCalculatorImpl(BillingFixtures.properties());

    @Test
    void upgradeCreditsTheUnusedDaysAndStartsANewPeriodToday() {
        Subscription current = subscription(STANDARD, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 11, 25),
            LocalDate.of(2026, 12, 25));

        PlanQuote quote = calculator.quote(current, PREMIUM, BillingCycle.MONTHLY, TODAY);

        assertEquals(QuoteKind.PAY, quote.kind());
        assertEquals(699_000, quote.price());
        assertEquals(149_500, quote.credit());
        assertEquals(549_500, quote.amount());
        assertEquals(TODAY, quote.effectiveDate());
        assertEquals(LocalDate.of(2027, 1, 10), quote.periodEnd());
    }

    @Test
    void renewingTheSamePlanExtendsFromTheCurrentPeriodEnd() {
        Subscription current = subscription(STANDARD, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 11, 25),
            LocalDate.of(2026, 12, 25));

        PlanQuote quote = calculator.quote(current, STANDARD, BillingCycle.MONTHLY, TODAY);

        assertEquals(QuoteKind.PAY, quote.kind());
        assertEquals(0, quote.credit());
        assertEquals(299_000, quote.amount());
        assertEquals(LocalDate.of(2027, 1, 25), quote.periodEnd());
    }

    @Test
    void downgradeIsScheduledForThePeriodEndWithoutPayment() {
        Subscription current = subscription(PREMIUM, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 11, 25),
            LocalDate.of(2026, 12, 25));

        PlanQuote quote = calculator.quote(current, STANDARD, BillingCycle.MONTHLY, TODAY);

        assertEquals(QuoteKind.SCHEDULE, quote.kind());
        assertEquals(0, quote.amount());
        assertEquals(LocalDate.of(2026, 12, 25), quote.effectiveDate());
    }

    @Test
    void payingDuringTheTrialKeepsTheRemainingTrialDays() {
        Subscription current = subscription(STANDARD, SubscriptionStatus.TRIALING, LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 15));

        PlanQuote quote = calculator.quote(current, PREMIUM, BillingCycle.MONTHLY, TODAY);

        assertEquals(QuoteKind.PAY, quote.kind());
        assertEquals(0, quote.credit());
        assertEquals(699_000, quote.amount());
        assertEquals(LocalDate.of(2027, 1, 15), quote.periodEnd());
    }

    @Test
    void lapsedSubscriptionPaysTheFullPriceFromToday() {
        Subscription current = subscription(PREMIUM, SubscriptionStatus.PAST_DUE, LocalDate.of(2026, 11, 8),
            LocalDate.of(2026, 12, 8));

        PlanQuote quote = calculator.quote(current, PREMIUM, BillingCycle.MONTHLY, TODAY);

        assertEquals(QuoteKind.PAY, quote.kind());
        assertEquals(699_000, quote.amount());
        assertEquals(LocalDate.of(2027, 1, 10), quote.periodEnd());
    }

    @Test
    void creditAboveThePriceChargesTheMinimumAndTurnsTheRestIntoDays() {
        Subscription current = subscription(PREMIUM, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 12, 1),
            LocalDate.of(2027, 12, 1));
        current.setBillingCycle(BillingCycle.YEARLY);

        PlanQuote quote = calculator.quote(current, HIGHCLASS, BillingCycle.MONTHLY, TODAY);

        assertEquals(QuoteKind.PAY, quote.kind());
        assertEquals(6_817_643, quote.credit());
        assertEquals(10_000, quote.amount());
        assertEquals(110, quote.bonusDays());
        assertEquals(LocalDate.of(2027, 4, 30), quote.periodEnd());
    }

    @Test
    void freePlanIsScheduledWhileRunningAndImmediateOnceLapsed() {
        Subscription running = subscription(PREMIUM, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 11, 25),
            LocalDate.of(2026, 12, 25));
        Subscription lapsed = subscription(PREMIUM, SubscriptionStatus.PAST_DUE, LocalDate.of(2026, 11, 8),
            LocalDate.of(2026, 12, 8));
        Subscription onFree = subscription(FREE, SubscriptionStatus.ACTIVE, TODAY, TODAY.plusMonths(1));

        assertEquals(QuoteKind.SCHEDULE, calculator.quote(running, FREE, BillingCycle.MONTHLY, TODAY).kind());
        assertEquals(QuoteKind.SWITCH_NOW, calculator.quote(lapsed, FREE, BillingCycle.MONTHLY, TODAY).kind());
        assertEquals(QuoteKind.NONE, calculator.quote(onFree, FREE, BillingCycle.MONTHLY, TODAY).kind());
    }

    @Test
    void yearlyCycleCostsTheConfiguredMonths() {
        assertEquals(2_990_000, calculator.cyclePrice(STANDARD, BillingCycle.YEARLY));
        assertEquals(12, calculator.months(BillingCycle.YEARLY));
    }
}
