package omniseller.omniseller_be.product;

import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.product.service.implement.PricingServiceImpl;
import omniseller.omniseller_be.product.service.implement.ProfitCalculatorImpl;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import omniseller.omniseller_be.shop.service.ShopService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PricingServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();

    private final ShopService shopService = mock(ShopService.class);
    private final FeeScheduleService feeScheduleService = mock(FeeScheduleService.class);
    private final PricingServiceImpl pricingService =
        new PricingServiceImpl(shopService, feeScheduleService, new ProfitCalculatorImpl(), new PermissionEvaluatorImpl());

    @Test
    void changingTheFeeScheduleMovesTheBreakevenAndTargetPrices() {
        when(shopService.getPricingProfile(WORKSPACE_ID, SHOP_ID))
            .thenReturn(new ShopPricingProfile(SHOP_ID, Channel.SHOPEE, ShopType.NORMAL, BusinessEntity.HOUSEHOLD));
        when(feeScheduleService.resolve(any(), any(), any(), any(), any()))
            .thenReturn(fees("11"), fees("14"));
        PricingRequest request = new PricingRequest(SHOP_ID, 200_000L, 90_000L, null, null, null, null, null, null,
            BigDecimal.TEN);

        PricingResponse before = pricingService.calculate(WORKSPACE_ID, request);
        PricingResponse after = pricingService.calculate(WORKSPACE_ID, request);

        assertThat(before.breakdown().totalFees()).isEqualTo(35_000);
        assertThat(after.breakdown().totalFees()).isEqualTo(41_000);
        assertThat(before.breakevenPrice()).isEqualTo(109_091L);
        assertThat(after.breakevenPrice()).isEqualTo(113_207L);
        assertThat(after.priceForTargetMargin()).isGreaterThan(before.priceForTargetMargin());
    }

    private static FeeResolution fees(String commissionPct) {
        return new FeeResolution(List.of(
            new FeeLine(FeeType.COMMISSION, new BigDecimal(commissionPct), 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.PAYMENT, new BigDecimal("5"), 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.TAX_VAT, BigDecimal.ONE, 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.TAX_PIT, new BigDecimal("0.5"), 0, null, FeeBase.PRICE, null)), List.of());
    }
}
