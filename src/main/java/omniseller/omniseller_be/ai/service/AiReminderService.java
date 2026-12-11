package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;

import java.util.List;
import java.util.UUID;

public interface AiReminderService {

    List<AiReminderResponse> getActiveReminders(UUID workspaceId);

    void dismissReminder(UUID reminderId);

    void resolveReminder(UUID reminderId);

    AiReminderResponse snoozeReminder(UUID reminderId, int days);

    int scanAndCreateReminders(UUID workspaceId);
}
