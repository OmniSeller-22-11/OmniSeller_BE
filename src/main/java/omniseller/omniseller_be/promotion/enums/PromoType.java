package omniseller.omniseller_be.promotion.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum PromoType {
    VOUCHER, FLASH_SALE, COMBO;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
