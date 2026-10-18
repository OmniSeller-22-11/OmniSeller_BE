package omniseller.omniseller_be.ads.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AdObjective {
    CONVERSIONS, TRAFFIC, AWARENESS;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
