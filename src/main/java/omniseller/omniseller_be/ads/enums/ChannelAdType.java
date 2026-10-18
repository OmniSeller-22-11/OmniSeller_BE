package omniseller.omniseller_be.ads.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ChannelAdType {
    SHOPEE_ADS, TIKTOK_ADS;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
