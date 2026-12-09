package omniseller.omniseller_be.product.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProfitInput(
    long price,
    long costOfGoods,
    long shippingCost,
    long packagingCost,
    long shopVoucher,
    long adCostPerOrder,
    List<FeeLine> fees,
    BigDecimal deliveredRate
) {
}
