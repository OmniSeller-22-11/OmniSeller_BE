package omniseller.omniseller_be.billing.service.implement;

import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

final class BillingFixtures {

    static final String ZONE = "Asia/Ho_Chi_Minh";
    static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    static final Clock CLOCK = Clock.fixed(TODAY.atTime(10, 0).atZone(ZoneId.of(ZONE)).toInstant(), ZoneOffset.UTC);
    static final String CHECKSUM = "test-checksum-key";

    static final Plan FREE = plan(4, "free", "Free", 0, 1, 0);
    static final Plan STANDARD = plan(1, "standard", "Standard", 299_000, 2, 1);
    static final Plan PREMIUM = plan(2, "premium", "Premium", 699_000, 5, 3);
    static final Plan HIGHCLASS = plan(3, "highclass", "Highclass", 1_499_000, 10, -1);

    private BillingFixtures() {
    }

    static BillingProperties properties() {
        return properties(CHECKSUM);
    }

    static BillingProperties properties(String checksumKey) {
        return new BillingProperties(ZONE, "free", "standard", 14, 3, 10, 10_000, 30, 60,
            "http://localhost:3000", "/settings/plans", List.of("monthly", "yearly"),
            new BillingProperties.Payos("http://localhost:0", "client", "key", checksumKey, "TT", 9, 5));
    }

    static Subscription subscription(Plan plan, SubscriptionStatus status, LocalDate start, LocalDate end) {
        Subscription subscription = new Subscription();
        subscription.setId(UUID.randomUUID());
        subscription.setPlan(plan);
        subscription.setBillingCycle(BillingCycle.MONTHLY);
        subscription.setStatus(status);
        subscription.setCurrentPeriodStart(start);
        subscription.setCurrentPeriodEnd(end);
        subscription.setAiUsedCount(0);
        subscription.setAiQuotaResetDate(end);
        return subscription;
    }

    static Plan plan(int id, String code, String name, int price, int shops, int staff) {
        Plan plan = new Plan();
        plan.setId((short) id);
        plan.setCode(code);
        plan.setName(name);
        plan.setPriceMonthly(price);
        plan.setMaxShops((short) shops);
        plan.setMaxStaff((short) staff);
        plan.setAiQuotaMonthly(50);
        plan.setSyncIntervalMin((short) 60);
        plan.setFeatureFlags(List.of("product", "workspace", "ai"));
        return plan;
    }
}
