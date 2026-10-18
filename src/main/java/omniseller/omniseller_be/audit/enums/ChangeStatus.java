package omniseller.omniseller_be.audit.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ChangeStatus {
    PENDING, CONFIRMED, APPLIED, FAILED, REVERTED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
