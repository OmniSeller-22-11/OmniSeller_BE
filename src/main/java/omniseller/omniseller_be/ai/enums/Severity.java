package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Severity {
    CRITICAL, WARNING, INFO;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
