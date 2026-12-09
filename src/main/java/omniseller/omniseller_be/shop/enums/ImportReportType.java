package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ImportReportType {
    ORDERS, PRODUCTS;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
