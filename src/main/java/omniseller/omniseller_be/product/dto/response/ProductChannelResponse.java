package omniseller.omniseller_be.product.dto.response;

import java.util.UUID;

public record ProductChannelResponse(
    UUID shopId,
    String shopName,
    String channel,
    String externalSku,
    String externalItemId,
    Long channelPrice,
    Integer channelStock,
    String channelStatus
) {
}
