package omniseller.omniseller_be.ai.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record AiInteractionRequest(
    UUID productId,
    UUID shopId,
    String contextLabel,
    @NotBlank String selectedText,
    @NotBlank String userQuestion
) {
}
