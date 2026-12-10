package omniseller.omniseller_be.order.dto;

import java.time.LocalDate;
import java.util.UUID;

public record LineCost(
    LocalDate date,
    UUID shopId,
    UUID productId,
    String sku,
    String name,
    Long costOfGoods,
    Long shippingCost,
    long units,
    long revenue,
    long orders
) {
}
