package omniseller.omniseller_be.audit.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ActionType {
    LOGIN, PRODUCT, PRICE, PERMISSION, PLAN, MEMBER, AI, ADS, PROMOTION, SHOP;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
