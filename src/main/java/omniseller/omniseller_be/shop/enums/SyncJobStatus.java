package omniseller.omniseller_be.shop.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SyncJobStatus {
    RUNNING, COMPLETED, FAILED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
