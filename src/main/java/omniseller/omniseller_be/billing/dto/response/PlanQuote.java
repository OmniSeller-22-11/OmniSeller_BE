package omniseller.omniseller_be.billing.dto.response;

import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.QuoteKind;

import java.time.LocalDate;

public record PlanQuote(
    QuoteKind kind,
    int planId,
    String planCode,
    String planName,
    BillingCycle billingCycle,
    long price,
    long credit,
    long amount,
    int bonusDays,
    LocalDate effectiveDate,
    LocalDate periodEnd
) {
}
