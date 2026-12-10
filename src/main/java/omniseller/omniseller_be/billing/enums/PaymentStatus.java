package omniseller.omniseller_be.billing.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum PaymentStatus {
    PENDING, PAID, CANCELLED, EXPIRED, FAILED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
