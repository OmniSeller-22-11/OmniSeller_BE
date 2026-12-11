package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.ProfitInput;

import java.math.BigDecimal;
import java.util.Optional;

public interface ProfitCalculator {

    ProfitBreakdown calculate(ProfitInput input);

    Optional<BigDecimal> targetRoas(ProfitBreakdown breakdown, BigDecimal targetMarginPct);

    Optional<BigDecimal> targetRoasReported(ProfitBreakdown breakdown, BigDecimal targetMarginPct);

    Optional<Long> breakevenPrice(ProfitInput input);

    Optional<Long> priceForMargin(ProfitInput input, BigDecimal targetMarginPct);
}
