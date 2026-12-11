package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ReminderType {
    ADS_BELOW_BREAKEVEN, STOCK_LOW, MISSING_KEYWORDS, PRICE_BELOW_BREAKEVEN, PROMOTION_NEGATIVE_MARGIN,
    LISTING_VIOLATION, SHOP_SYNC;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
