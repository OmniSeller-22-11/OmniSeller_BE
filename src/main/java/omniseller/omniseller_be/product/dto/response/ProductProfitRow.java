package omniseller.omniseller_be.product.dto.response;

import omniseller.omniseller_be.product.enums.FeeType;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductProfitRow(
    UUID productId,
    String productName,
    String productSku,
    UUID shopId,
    String shopName,
    String channel,
    Long price,
    Long costOfGoods,
    long shippingCost,
    long adCostPerOrder,
    Long profitPerOrder,
    BigDecimal marginPct,
    Long breakevenPrice,
    List<FeeType> missingFeeTypes
) {
}
