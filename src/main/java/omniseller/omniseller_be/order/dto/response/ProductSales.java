package omniseller.omniseller_be.order.dto.response;

import java.util.UUID;

public record ProductSales(
    UUID shopId,
    UUID productId,
    String sku,
    String name,
    long units,
    long revenue,
    Long profit
) {
}
