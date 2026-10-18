package omniseller.omniseller_be.ads.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum CampaignHealth {
    GOOD, BELOW_BREAKEVEN;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
