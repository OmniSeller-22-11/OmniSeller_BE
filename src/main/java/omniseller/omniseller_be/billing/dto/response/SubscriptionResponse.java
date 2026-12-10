package omniseller.omniseller_be.billing.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionResponse(
    UUID id, String planCode, String planName, int priceMonthly,
    String billingCycle, LocalDate currentPeriodStart, LocalDate currentPeriodEnd,
    String status, int aiUsedCount, int aiQuotaMonthly, LocalDate aiQuotaResetDate,
    String pendingPlanCode, String pendingPlanName, String pendingBillingCycle, LocalDate graceUntil
) {}
