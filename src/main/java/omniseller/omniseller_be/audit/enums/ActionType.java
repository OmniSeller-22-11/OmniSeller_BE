package omniseller.omniseller_be.audit.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ActionType {
    LOGIN, PRODUCT, PRICE, PERMISSION, PLAN;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
