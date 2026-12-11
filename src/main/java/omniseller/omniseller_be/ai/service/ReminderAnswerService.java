package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;

import java.util.Optional;
import java.util.UUID;

public interface ReminderAnswerService {

    int prepare(UUID workspaceId);

    Optional<AiInteractionResponse> open(UUID workspaceId, UUID membershipId, UUID reminderId);
}
