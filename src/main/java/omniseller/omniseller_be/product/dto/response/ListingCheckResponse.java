package omniseller.omniseller_be.product.dto.response;

import omniseller.omniseller_be.product.listing.ListingRules;

import java.util.List;

public record ListingCheckResponse(
    String channel,
    String rulesVersion,
    int score,
    List<ListingCriterion> criteria,
    ListingRules.ChannelLimits limits,
    int titleLength,
    int descriptionLength,
    int imageCount,
    int tagCount,
    int categoryDepth
) {
}
