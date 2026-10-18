package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Channel {
    SHOPEE, TIKTOK_SHOP, WEBSITE;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
