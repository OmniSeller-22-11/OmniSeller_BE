package omniseller.omniseller_be.billing.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum BillingCycle {
    MONTHLY, YEARLY;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
