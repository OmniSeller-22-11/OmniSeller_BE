package omniseller.omniseller_be.product.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum StockStatus {
    SAFE, LOW, OUT;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
