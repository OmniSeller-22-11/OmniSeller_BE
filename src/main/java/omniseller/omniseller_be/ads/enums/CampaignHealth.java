package omniseller.omniseller_be.ads.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum CampaignHealth {
    GOOD, BELOW_TARGET, BELOW_BREAKEVEN, NO_DATA;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
