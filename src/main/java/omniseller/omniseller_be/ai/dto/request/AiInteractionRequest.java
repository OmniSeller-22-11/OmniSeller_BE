package omniseller.omniseller_be.ai.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AiInteractionRequest(
    UUID productId,
    UUID shopId,
    @Size(max = 200) String contextLabel,
    @NotBlank @Size(max = 4000) String selectedText,
    @NotBlank @Size(max = 1000) String userQuestion,
    @Size(max = 20) String template,
    @Size(max = 40) String screen,
    @Valid AiPriceInputs priceInputs,
    UUID campaignId,
    UUID promotionId,
    @Valid AiListingInputs listingInputs,
    @Valid AiReportInputs reportInputs
) {
}
