package omniseller.omniseller_be.product.dto;

import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;

import java.math.BigDecimal;

public record FeeLine(
    FeeType type,
    BigDecimal ratePct,
    long fixedAmount,
    Long capAmount,
    FeeBase base,
    String sourceUrl
) {
}
