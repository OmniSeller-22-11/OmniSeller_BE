package omniseller.omniseller_be.product.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ChannelItemStatus {
    NORMAL, BANNED, UNLISTED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
