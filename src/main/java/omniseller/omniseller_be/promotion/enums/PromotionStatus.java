package omniseller.omniseller_be.promotion.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum PromotionStatus {
    DRAFT, ACTIVE, ENDED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
