package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PricingServiceImpl implements PricingService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ShopService shopService;
    private final FeeScheduleService feeScheduleService;
    private final ProfitCalculator profitCalculator;
    private final PermissionEvaluator permissionEvaluator;

    public PricingServiceImpl(ShopService shopService, FeeScheduleService feeScheduleService,
                              ProfitCalculator profitCalculator,
                              PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.shopService = shopService;
        this.feeScheduleService = feeScheduleService;
        this.profitCalculator = profitCalculator;
    }

    @Override
    public PricingResponse calculate(UUID workspaceId, PricingRequest request) {
        permissionEvaluator.requireShop(request.shopId());
        ShopPricingProfile shop = shopService.getPricingProfile(workspaceId, request.shopId());
        return compute(request, resolve(shop, request.categoryCode()));
    }

    @Override
    public List<PricingResponse> calculateAll(UUID workspaceId, UUID shopId, List<PricingRequest> requests) {
        if (requests.isEmpty()) {
            return List.of();
        }
        ShopPricingProfile shop = shopService.getPricingProfile(workspaceId, shopId);
        Map<String, FeeResolution> feesByCategory = new HashMap<>();
        return requests.stream()
            .map(request -> compute(request, feesByCategory.computeIfAbsent(
                request.categoryCode() == null ? "" : request.categoryCode(),
                category -> resolve(shop, request.categoryCode()))))
            .toList();
    }

    private FeeResolution resolve(ShopPricingProfile shop, String categoryCode) {
        return feeScheduleService.resolve(shop.channel(), categoryCode, shop.shopType(), shop.businessEntity(),
            LocalDate.now());
    }

    private PricingResponse compute(PricingRequest request, FeeResolution fees) {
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
