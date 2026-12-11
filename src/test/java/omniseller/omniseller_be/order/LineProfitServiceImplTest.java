package omniseller.omniseller_be.order;

import omniseller.omniseller_be.order.dto.LineCost;
import omniseller.omniseller_be.order.dto.LineProfits;
import omniseller.omniseller_be.order.service.implement.LineProfitServiceImpl;
import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.service.PricingService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LineProfitServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);

    private final PricingService pricingService = mock(PricingService.class);
    private final LineProfitServiceImpl service = new LineProfitServiceImpl(pricingService);

    @Test
    void pricesTheAverageOrderAndMultipliesTheMarginByOrders() {
        when(pricingService.calculateAll(eq(WORKSPACE_ID), eq(SHOP_ID), any())).thenReturn(List.of(priced(42_000)));

        LineProfits result = service.profits(WORKSPACE_ID, List.of(
            new LineCost(DAY, SHOP_ID, UUID.randomUUID(), "K-1", "Ấm", 120_000L, 15_000L, 6, 1_200_000, 4),
            new LineCost(DAY, SHOP_ID, UUID.randomUUID(), "S-1", "Ống hút", null, null, 3, 90_000, 3),
            new LineCost(DAY, SHOP_ID, null, null, "Quà tặng", 0L, null, 1, 0, 1)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PricingRequest>> requests = ArgumentCaptor.forClass(List.class);
        verify(pricingService).calculateAll(eq(WORKSPACE_ID), eq(SHOP_ID), requests.capture());
        assertThat(requests.getValue()).singleElement().satisfies(request -> {
            assertThat(request.price()).isEqualTo(300_000);
            assertThat(request.costOfGoods()).isEqualTo(180_000);
            assertThat(request.shippingCost()).isEqualTo(15_000);
        });
        assertThat(result.lines()).extracting(line -> line.profit()).containsExactly(168_000L, null, null);
        assertThat(result.missingFeeTypes()).containsExactly("service");
    }

    @Test
    void skipsPricingWhenNoLineHasACost() {
        LineProfits result = service.profits(WORKSPACE_ID, List.of(
            new LineCost(DAY, SHOP_ID, null, null, "Quà tặng", null, null, 1, 50_000, 1)));

        assertThat(result.lines()).singleElement().satisfies(line -> assertThat(line.profit()).isNull());
        assertThat(result.missingFeeTypes()).isEmpty();
    }

    private static PricingResponse priced(long margin) {
        ProfitBreakdown breakdown = new ProfitBreakdown(300_000, 180_000, List.of(), 63_000, 15_000, 0, 0, margin,
            new BigDecimal("14.00"), 0, margin, new BigDecimal("14.00"), BigDecimal.ONE, null, null);
        return new PricingResponse(breakdown, List.of(FeeType.SERVICE), null, null, null, null, null);
    }
}
