package omniseller.omniseller_be.ai.dto.request;

import jakarta.validation.constraints.NotNull;

public record SnoozeReminderRequest(@NotNull Integer days) {
}
