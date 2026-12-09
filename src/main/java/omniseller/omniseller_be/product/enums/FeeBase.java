package omniseller.omniseller_be.product.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum FeeBase {
    PRICE, PRICE_AFTER_SHOP_VOUCHER;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
