package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SyncSource {
    API, FILE;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
