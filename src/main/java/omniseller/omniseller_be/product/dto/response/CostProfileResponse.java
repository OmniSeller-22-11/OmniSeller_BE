package omniseller.omniseller_be.product.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CostProfileResponse(
    UUID id,
    UUID productId,
    String productName,
    String productSku,
    UUID shopId,
    String shopName,
    BigDecimal platformFeePct,
    Long shippingCost,
    Long adCostPerOrder,
    Long netProfit,
    BigDecimal netMarginPct,
    Long breakevenPrice,
    Instant updatedAt
) {
}
