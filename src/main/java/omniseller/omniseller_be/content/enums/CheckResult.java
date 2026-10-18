package omniseller.omniseller_be.content.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum CheckResult {
    PASS, FAIL, WARNING;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
