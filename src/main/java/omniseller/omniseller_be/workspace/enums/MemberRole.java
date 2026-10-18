package omniseller.omniseller_be.workspace.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MemberRole {
    OWNER, MANAGER, STAFF;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
