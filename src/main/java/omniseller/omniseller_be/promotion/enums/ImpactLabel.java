package omniseller.omniseller_be.promotion.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ImpactLabel {
    LOSS, LOW, GOOD;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
