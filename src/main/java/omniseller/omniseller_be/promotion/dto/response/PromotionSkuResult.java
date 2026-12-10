package omniseller.omniseller_be.promotion.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record PromotionSkuResult(
    UUID productId,
    String sku,
    String name,
    long price,
    Long costOfGoods,
    int unitsPerOrder,
    long orderValue,
    long discount,
    Long profitBefore,
    Long profitAfter,
    BigDecimal marginAfterPct,
    String impact
) {
}
