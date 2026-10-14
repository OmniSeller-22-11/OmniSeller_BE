package omniseller.omniseller_be.ai.dto.response;

import java.time.Instant;
import java.util.UUID;

public record AiInteractionResponse(
    UUID id,
    UUID membershipId,
    UUID productId,
    UUID shopId,
    String contextLabel,
    String selectedText,
    String userQuestion,
    String verdict,
    String riskLevel,
    String aiReason,
    String aiSuggestion,
    String userAction,
    Instant createdAt
) {
}
