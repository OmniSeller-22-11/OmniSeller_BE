package omniseller.omniseller_be.product.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum FeeType {
    COMMISSION, PAYMENT, SERVICE, TAX_VAT, TAX_PIT;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
