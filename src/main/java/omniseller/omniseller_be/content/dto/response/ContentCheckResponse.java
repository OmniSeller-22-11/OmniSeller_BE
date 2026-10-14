package omniseller.omniseller_be.content.dto.response;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ContentCheckResponse(
    UUID id,
    UUID productListingId,
    Short score,
    Short maxScore,
    String bannedWordsResult,
    Map<String, Object> bannedWordsDetail,
    String titleLengthResult,
    String seoKeywordsResult,
    Map<String, Object> seoKeywordsDetail,
    String listingRulesResult,
    String formattingResult,
    Instant checkedAt
) {
}
