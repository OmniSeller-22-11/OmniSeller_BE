package omniseller.omniseller_be.product.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum StockStatus {
    SAFE, LOW, OUT;

    private static final int LOW_STOCK_THRESHOLD = 10;

    public static StockStatus forQuantity(int stock) {
        if (stock <= 0) {
            return OUT;
        }
        return stock < LOW_STOCK_THRESHOLD ? LOW : SAFE;
    }

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
