package omniseller.omniseller_be.audit.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ChangeTargetType {
    PRODUCT_LISTING, AD_CAMPAIGN, PROMOTION;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
