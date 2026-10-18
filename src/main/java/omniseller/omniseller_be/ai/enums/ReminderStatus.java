package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ReminderStatus {
    OPEN, DISMISSED, RESOLVED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
