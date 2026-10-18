package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AiVerdict {
    OK, NEEDS_IMPROVEMENT, RISKY;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
