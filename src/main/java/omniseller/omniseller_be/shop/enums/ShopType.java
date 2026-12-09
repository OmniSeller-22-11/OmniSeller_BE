package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ShopType {
    NORMAL, MALL;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
