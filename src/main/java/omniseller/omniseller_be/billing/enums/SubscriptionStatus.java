package omniseller.omniseller_be.billing.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SubscriptionStatus {
    TRIALING, ACTIVE, PAST_DUE, EXPIRED, CANCELLED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }

    public boolean usable() {
        return this == TRIALING || this == ACTIVE || this == PAST_DUE;
    }
}
