package omniseller.omniseller_be.promotion.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum DiscountMode {
    PERCENT, FIXED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
