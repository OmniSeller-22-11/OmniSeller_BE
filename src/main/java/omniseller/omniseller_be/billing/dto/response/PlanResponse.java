package omniseller.omniseller_be.billing.dto.response;

import java.util.List;

public record PlanResponse(
    int id, String code, String name, int priceMonthly,
    int maxShops, int maxStaff, int aiQuotaMonthly,
    int syncIntervalMin, List<String> featureFlags, long priceYearly
) {}
