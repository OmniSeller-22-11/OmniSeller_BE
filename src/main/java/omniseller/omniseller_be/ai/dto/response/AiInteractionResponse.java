package omniseller.omniseller_be.ai.dto.response;

import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.enums.AiTemplate;
import omniseller.omniseller_be.ai.enums.AiVerdict;
import omniseller.omniseller_be.ai.enums.RiskLevel;
import omniseller.omniseller_be.ai.enums.UserAction;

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
    AiVerdict verdict,
    RiskLevel riskLevel,
    String aiReason,
    String aiSuggestion,
    UserAction userAction,
    Instant createdAt,
    AiTemplate template,
    String screen,
    String headline,
    AiAnswer answer,
    AiConfidence confidence,
    boolean cached,
    boolean fallback,
    String model,
    String dismissReason
) {
}
