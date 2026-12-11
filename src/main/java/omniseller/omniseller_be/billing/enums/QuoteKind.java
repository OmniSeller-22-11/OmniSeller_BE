package omniseller.omniseller_be.billing.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum QuoteKind {
    PAY, SCHEDULE, SWITCH_NOW, NONE;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
