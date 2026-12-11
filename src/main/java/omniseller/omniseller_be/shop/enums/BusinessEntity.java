package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum BusinessEntity {
    HOUSEHOLD, ENTERPRISE;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
