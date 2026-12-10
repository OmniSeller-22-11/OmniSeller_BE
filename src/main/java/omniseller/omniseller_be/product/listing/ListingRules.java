package omniseller.omniseller_be.product.listing;

import java.math.BigDecimal;
import java.util.Map;

public record ListingRules(
    String version,
    String defaultChannel,
    Map<String, ChannelLimits> channels,
    Map<String, Integer> weights,
    BigDecimal capsRatioMax,
    int repeatedWordMax,
    int paragraphLength
) {

    public record ChannelLimits(
        int titleMin,
        int titleMax,
        int descriptionMin,
        int descriptionMax,
        int imagesMin,
        int imagesRecommended,
        int tagsMin,
        int categoryDepthMin
    ) {
    }

    public ChannelLimits limits(String channel) {
        ChannelLimits limits = channel == null ? null : channels.get(channel);
        return limits == null ? channels.get(defaultChannel) : limits;
    }

    public String channelOrDefault(String channel) {
        return channel != null && channels.containsKey(channel) ? channel : defaultChannel;
    }
}
