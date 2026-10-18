package omniseller.omniseller_be.product.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ProductStatus {
    ACTIVE, PAUSED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
