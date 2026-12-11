package omniseller.omniseller_be.shop.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ShopResponse(
    UUID id,
    String channel,
    String shopName,
    String externalShopId,
    String connectionStatus,
    Instant lastSyncedAt,
    Integer productCount,
    Instant tokenExpiresAt
) {
}
