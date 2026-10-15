package omniseller.omniseller_be.order.dto.response;

import java.time.Instant;
import java.util.UUID;

public record OrderHeaderResponse(
    UUID id,
    UUID shopId,
    String externalOrderId,
    String status,
    Short itemCount,
    Long totalAmount,
    Instant orderedAt,
    Instant syncedAt
) {
}
