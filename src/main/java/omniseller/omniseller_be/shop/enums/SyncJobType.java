package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SyncJobType {
    PRODUCT, ORDER, FULL, ADS;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
