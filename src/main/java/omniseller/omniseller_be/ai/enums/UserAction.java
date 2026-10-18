package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum UserAction {
    APPLIED, COPIED, DISMISSED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
