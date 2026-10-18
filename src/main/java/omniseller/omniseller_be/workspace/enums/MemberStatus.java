package omniseller.omniseller_be.workspace.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MemberStatus {
    ACTIVE, INVITED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
