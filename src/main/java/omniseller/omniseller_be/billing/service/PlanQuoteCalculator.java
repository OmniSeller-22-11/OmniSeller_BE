package omniseller.omniseller_be.billing.service;

import omniseller.omniseller_be.billing.dto.response.PlanQuote;
import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;

import java.time.LocalDate;

public interface PlanQuoteCalculator {

    PlanQuote quote(Subscription current, Plan target, BillingCycle cycle, LocalDate today);

    long cyclePrice(Plan plan, BillingCycle cycle);

    int months(BillingCycle cycle);

    boolean extendsCurrentPeriod(Subscription current, Plan target, BillingCycle cycle);
}
