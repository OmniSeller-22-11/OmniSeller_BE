package omniseller.omniseller_be.order.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ProductOrderLineResponse(
    String externalOrderId,
    Instant orderedAt,
    String status,
    UUID shopId,
    int quantity,
    long unitPrice
) {
}
