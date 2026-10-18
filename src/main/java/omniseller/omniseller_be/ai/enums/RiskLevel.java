package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RiskLevel {
    LOW, MEDIUM, HIGH;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
