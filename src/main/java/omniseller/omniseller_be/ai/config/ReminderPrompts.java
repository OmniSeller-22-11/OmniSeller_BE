package omniseller.omniseller_be.ai.config;

import omniseller.omniseller_be.ai.enums.ReminderType;

import java.util.Map;
import java.util.Optional;

public record ReminderPrompts(Map<String, Prompt> prompts) {

    public Optional<Prompt> forType(ReminderType type) {
        return type == null || prompts == null ? Optional.empty() : Optional.ofNullable(prompts.get(type.toJson()));
    }

    public record Prompt(
        String template,
        String screen,
        String question,
        String subject
    ) {
    }
}
