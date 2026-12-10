package omniseller.omniseller_be.order;

import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.order.config.ReportProperties;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;
import omniseller.omniseller_be.order.repository.OrderHeaderRepository;
import omniseller.omniseller_be.order.repository.OrderLineRepository;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.order.dto.LineProfits;
import omniseller.omniseller_be.order.dto.ReportRawData;
import omniseller.omniseller_be.order.service.LineProfitService;
import omniseller.omniseller_be.order.service.implement.OrderServiceImpl;
import omniseller.omniseller_be.order.service.implement.ReportBreakdownCalculatorImpl;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import omniseller.omniseller_be.order.dto.LineCost;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderServiceReportTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final ReportProperties PROPERTIES = new ReportProperties("Asia/Ho_Chi_Minh", 14, 30, 90, 5, 6,
        new BigDecimal("3"), new BigDecimal("40"), new BigDecimal("20"), new BigDecimal("50"), new BigDecimal("80"));

    private final OrderHeaderRepository headers = mock(OrderHeaderRepository.class);
    private final OrderLineRepository lines = mock(OrderLineRepository.class);
    private final ShopRepository shops = mock(ShopRepository.class);
    private final FeatureGateService featureGate = mock(FeatureGateService.class);
    private final LineProfitService lineProfits = mock(LineProfitService.class);
    private final AdCampaignService ads = mock(AdCampaignService.class);
    private final OrderServiceImpl service = new OrderServiceImpl(headers, lines, shops, featureGate,
        new ReportBreakdownCalculatorImpl(PROPERTIES), PROPERTIES, lineProfits, ads, new PermissionEvaluatorImpl());

    @Test
    void mapsDailyAndSkuRowsIntoABreakdownForTheDefaultPeriod() {
        Shop shop = new Shop();
        shop.setId(SHOP_ID);
        shop.setChannel(Channel.SHOPEE);
        shop.setShopName("Shopee Chính");
        when(shops.findByWorkspaceId(WORKSPACE_ID)).thenReturn(List.of(shop));
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        when(headers.aggregateDailyByShop(any(), any(), any(), eq("Asia/Ho_Chi_Minh"))).thenReturn(List.<Object[]>of(
            new Object[]{Date.valueOf(today), SHOP_ID, 3L, 600_000L, 1L, 200_000L},
            new Object[]{Date.valueOf(today.minusDays(20)), SHOP_ID, 2L, 300_000L, 0L, 0L}));
        when(lines.aggregateDailyLines(any(), any(), any(), eq("Asia/Ho_Chi_Minh"))).thenReturn(List.<Object[]>of(
            new Object[]{Date.valueOf(today), SHOP_ID, PRODUCT_ID, "BGN-900", "Bình giữ nhiệt", new BigDecimal("120000"),
                new BigDecimal("15000"), 3L, 570_000L, 3L}));
        when(lineProfits.profits(eq(WORKSPACE_ID), any())).thenAnswer(invocation -> {
            List<LineCost> costs = invocation.getArgument(1);
            assertThat(costs).singleElement().satisfies(cost -> {
                assertThat(cost.costOfGoods()).isEqualTo(120_000);
                assertThat(cost.shippingCost()).isEqualTo(15_000);
                assertThat(cost.orders()).isEqualTo(3);
            });
            return new LineProfits(List.of(new ReportRawData.LineRow(today, SHOP_ID, PRODUCT_ID, "BGN-900",
                "Bình giữ nhiệt", 3, 570_000, 90_000L)), List.of("service"));
        });

        ReportBreakdownResponse report = service.getReportBreakdown(WORKSPACE_ID, null, null);

        verify(featureGate).requireFeature(WORKSPACE_ID, "report");
        assertThat(report.days()).isEqualTo(14);
        assertThat(report.to()).isEqualTo(today);
        assertThat(report.from()).isEqualTo(today.minusDays(13));
        assertThat(report.current().gmv()).isEqualTo(600_000);
        assertThat(report.current().cancelledOrders()).isEqualTo(1);
        assertThat(report.previous().gmv()).isEqualTo(300_000);
        assertThat(report.skus()).singleElement().satisfies(sku -> assertThat(sku.sku()).isEqualTo("BGN-900"));
        assertThat(report.remainder().orderAdjustment()).isEqualTo(30_000);
        assertThat(report.current().profit()).isEqualTo(90_000);
        assertThat(report.missingFeeTypes()).containsExactly("service");
    }

    @Test
    void rejectsAPeriodOutsideTheConfiguredRange() {
        assertThatThrownBy(() -> service.getReportBreakdown(WORKSPACE_ID, 91, null))
            .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.getReportBreakdown(WORKSPACE_ID, 0, null))
            .isInstanceOf(BadRequestException.class);
    }
}
