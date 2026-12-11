package omniseller.omniseller_be.ai.config;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public record AiGuardrails(
    int headlineMaxLength,
    int maxReasons,
    int maxSuggestions,
    int maxFollowUps,
    int followUpMaxLength,
    int titleMaxLength,
    int smallIntegerLimit,
    List<String> promisePhrases,
    Map<String, ComputedPatch> computedPatches,
    Map<String, LengthPatch> lengthPatches
) {

    public AiGuardrails {
        computedPatches = computedPatches == null ? Map.of() : Map.copyOf(computedPatches);
        lengthPatches = lengthPatches == null ? Map.of() : Map.copyOf(lengthPatches);
    }

    public record LengthPatch(
        String minFact,
        String maxFact,
        String violation
    ) {
    }

    public record ComputedPatch(
        List<String> facts,
        String number,
        String mention,
        String computedViolation,
        String mentionViolation
    ) {
    }


    public Optional<String> findPromise(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalize(text);
        return promisePhrases.stream()
            .filter(phrase -> normalized.contains(normalize(phrase)))
            .findFirst();
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }
}
