package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Optional;

public enum AiConfidence {
    LOW, MEDIUM, HIGH;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }

    public static Optional<AiConfidence> fromJson(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
            .filter(confidence -> confidence.toJson().equalsIgnoreCase(value.strip()))
            .findFirst();
    }

    public AiConfidence atMost(AiConfidence ceiling) {
        return ordinal() <= ceiling.ordinal() ? this : ceiling;
    }
}
