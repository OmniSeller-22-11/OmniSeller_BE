package omniseller.omniseller_be.order.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum OrderStatus {
    PENDING, PACKING, SHIPPING, COMPLETED, CANCELLED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
