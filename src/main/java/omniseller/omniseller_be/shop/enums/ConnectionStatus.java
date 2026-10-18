package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ConnectionStatus {
    CONNECTED, SYNCING, NEEDS_RECONNECT, SYNC_ERROR;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
