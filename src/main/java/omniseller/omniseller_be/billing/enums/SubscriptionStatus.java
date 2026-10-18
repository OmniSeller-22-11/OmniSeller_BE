package omniseller.omniseller_be.billing.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SubscriptionStatus {
    ACTIVE, EXPIRED, CANCELLED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
