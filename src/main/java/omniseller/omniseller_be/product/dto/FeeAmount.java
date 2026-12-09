package omniseller.omniseller_be.product.dto;

import omniseller.omniseller_be.product.enums.FeeType;

import java.math.BigDecimal;

public record FeeAmount(
    FeeType type,
    BigDecimal ratePct,
    long amount,
    String sourceUrl
) {
}
