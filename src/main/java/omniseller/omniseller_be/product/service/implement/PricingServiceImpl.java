package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.ProfitInput;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProfitCalculator;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.service.ShopService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class PricingServiceImpl implements PricingService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ShopService shopService;
    private final FeeScheduleService feeScheduleService;
    private final ProfitCalculator profitCalculator;

    public PricingServiceImpl(ShopService shopService, FeeScheduleService feeScheduleService,
                              ProfitCalculator profitCalculator) {
        this.shopService = shopService;
        this.feeScheduleService = feeScheduleService;
        this.profitCalculator = profitCalculator;
    }

    @Override
    public PricingResponse calculate(UUID workspaceId, PricingRequest request) {
        ShopPricingProfile shop = shopService.getPricingProfile(workspaceId, request.shopId());
        FeeResolution fees = feeScheduleService.resolve(shop.channel(), request.categoryCode(), shop.shopType(),
            shop.businessEntity(), LocalDate.now());
        ProfitInput input = new ProfitInput(
            request.price(),
            request.costOfGoods(),
            orZero(request.shippingCost()),
            orZero(request.packagingCost()),
            orZero(request.shopVoucher()),
            orZero(request.adCostPerOrder()),
            fees.fees(),
            request.deliveredRatePct() == null ? BigDecimal.ONE : request.deliveredRatePct().divide(HUNDRED, MathContext.DECIMAL64));
        ProfitBreakdown breakdown = profitCalculator.calculate(input);
        BigDecimal target = request.targetMarginPct();
        return new PricingResponse(
            breakdown,
            fees.missingFeeTypes(),
            profitCalculator.breakevenPrice(input).orElse(null),
            target,
            target == null ? null : profitCalculator.priceForMargin(input, target).orElse(null),
            target == null ? null : profitCalculator.targetRoas(breakdown, target).orElse(null),
            target == null ? null : profitCalculator.targetRoasReported(breakdown, target).orElse(null));
    }

    private static long orZero(Long value) {
        return value == null ? 0L : value;
    }
}
