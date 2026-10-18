package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ReminderType {
    ADS_BELOW_BREAKEVEN, STOCK_LOW, MISSING_KEYWORDS;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
