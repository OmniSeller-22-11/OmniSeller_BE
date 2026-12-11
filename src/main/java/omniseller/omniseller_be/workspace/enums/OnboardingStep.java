package omniseller.omniseller_be.workspace.enums;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum OnboardingStep {
    PLAN, CONNECT, HEALTH, DONE;

    @JsonValue
    public String toJson() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<OnboardingStep> fromJson(String value) {
        return Arrays.stream(values()).filter(step -> step.toJson().equals(value)).findFirst();
    }
}
