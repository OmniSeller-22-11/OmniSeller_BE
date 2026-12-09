package omniseller.omniseller_be.product.dto;

import omniseller.omniseller_be.product.enums.FeeType;

import java.util.List;

public record FeeResolution(
    List<FeeLine> fees,
    List<FeeType> missingFeeTypes
) {
}
