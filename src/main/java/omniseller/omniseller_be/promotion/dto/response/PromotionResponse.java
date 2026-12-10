package omniseller.omniseller_be.promotion.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PromotionResponse(
    UUID id,
    String promoType,
    String discountMode,
    BigDecimal discountValue,
    Long maxDiscount,
    Long minOrderValue,
    Instant startsAt,
    Instant endsAt,
    List<String> appliedShopIds,
    String status,
    Instant createdAt,
    Integer usageLimit,
    long platformVoucherCost,
    Integer skuCount,
    Integer lossSkuCount,
    Integer lowSkuCount
) {
}
