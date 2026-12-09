package omniseller.omniseller_be.common.dto;

import java.time.Instant;
import java.util.List;

public record ImportedOrder(
    String externalOrderId,
    String status,
    Instant orderedAt,
    long totalAmount,
    int itemCount,
    List<ImportedOrderLine> lines
) {
}
