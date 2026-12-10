package omniseller.omniseller_be.ads;

import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.ads.dto.AdWindowTotals;
import omniseller.omniseller_be.ads.dto.request.AdSimulationRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignPerformanceResponse;
import omniseller.omniseller_be.ads.dto.response.AdEconomicsResponse;
import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.ads.enums.ChannelAdType;
import omniseller.omniseller_be.ads.repository.AdCampaignDailyRepository;
import omniseller.omniseller_be.ads.repository.AdCampaignRepository;
import omniseller.omniseller_be.ads.service.implement.AdCampaignServiceImpl;
import omniseller.omniseller_be.ai.eval.AiEvalContextFactory;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.product.service.implement.PricingServiceImpl;
import omniseller.omniseller_be.product.service.implement.ProfitCalculatorImpl;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdCampaignServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final UUID CAMPAIGN_ID = UUID.randomUUID();

    private final AdCampaignRepository campaigns = mock(AdCampaignRepository.class);
    private final AdCampaignDailyRepository daily = mock(AdCampaignDailyRepository.class);
    private final ProductService productService = mock(ProductService.class);
    private final ShopService shopService = mock(ShopService.class);
    private final FeeScheduleService feeScheduleService = mock(FeeScheduleService.class);
    private AdCampaignServiceImpl service;

    @BeforeEach
    void setUp() {
        when(shopService.getPricingProfile(WORKSPACE_ID, SHOP_ID))
            .thenReturn(new ShopPricingProfile(SHOP_ID, Channel.SHOPEE, ShopType.NORMAL, BusinessEntity.HOUSEHOLD));
        when(feeScheduleService.resolve(any(), any(), any(), any(), any())).thenReturn(new FeeResolution(List.of(
            new FeeLine(FeeType.COMMISSION, new BigDecimal("11"), 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.PAYMENT, new BigDecimal("5"), 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.TAX_VAT, BigDecimal.ONE, 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.TAX_PIT, new BigDecimal("0.5"), 0, null, FeeBase.PRICE, null)), List.of()));
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(90_000L));
        service = new AdCampaignServiceImpl(campaigns, daily, mock(ProductRepository.class), mock(ShopRepository.class),
            mock(WorkspaceRepository.class), mock(FeatureGateService.class), productService,
            mock(CostProfileService.class), new PricingServiceImpl(shopService, feeScheduleService,
                new ProfitCalculatorImpl(), new PermissionEvaluatorImpl()), AiEvalContextFactory.ADS,
            new PermissionEvaluatorImpl());
    }

    @Test
    void simulationShowsBreakevenTargetAndProjectedProfitOrLoss() {
        AdEconomicsResponse profitable = service.simulate(WORKSPACE_ID,
            new AdSimulationRequest(PRODUCT_ID, SHOP_ID, 100_000L, new BigDecimal("3.5"), null));
        AdEconomicsResponse losing = service.simulate(WORKSPACE_ID,
            new AdSimulationRequest(PRODUCT_ID, SHOP_ID, 100_000L, new BigDecimal("2"), null));

        assertThat(profitable.contributionMargin()).isEqualTo(75_000);
        assertThat(profitable.breakevenRoas()).isEqualByComparingTo("2.67");
        assertThat(profitable.targetRoas()).isEqualByComparingTo("3.64");
        assertThat(profitable.expectedDailyGmv()).isEqualTo(350_000);
        assertThat(profitable.expectedDailyOrders()).isEqualByComparingTo("1.8");
        assertThat(profitable.expectedDailyProfit()).isEqualTo(31_250);
        assertThat(profitable.expectedPeriodProfit()).isEqualTo(937_500);
        assertThat(profitable.profitable()).isTrue();
        assertThat(losing.expectedDailyProfit()).isEqualTo(-25_000);
        assertThat(losing.profitable()).isFalse();
    }

    @Test
    void simulationNeedsTheCostOfGoods() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(null));

        assertThatThrownBy(() -> service.simulate(WORKSPACE_ID,
            new AdSimulationRequest(PRODUCT_ID, SHOP_ID, 100_000L, BigDecimal.TWO, null)))
            .isInstanceOf(BadRequestException.class);
    }

    @Test
    void performanceUsesTheLatestDataDayAndFlagsCampaignsBelowBreakeven() {
        LocalDate asOf = LocalDate.now(ZoneId.of(AiEvalContextFactory.ADS.zone())).minusDays(1);
        when(campaigns.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign(95_000L)));
        when(daily.lastStatDate(CAMPAIGN_ID)).thenReturn(Optional.of(asOf));
        when(daily.totals(eq(CAMPAIGN_ID), any(), any())).thenAnswer(invocation -> {
            LocalDate from = invocation.getArgument(1);
            LocalDate to = invocation.getArgument(2);
            boolean shortWindow = ChronoUnit.DAYS.between(from, to) + 1 <= 7;
            return shortWindow
                ? new AdWindowTotals(700_000L, 1_400_000L, 7L, 7L, from, to)
                : new AdWindowTotals(3_000_000L, 9_000_000L, 45L, 30L, from, to);
        });
        when(daily.findByCampaignIdAndStatDateBetweenOrderByStatDate(eq(CAMPAIGN_ID), any(), any())).thenReturn(List.of());

        AdCampaignPerformanceResponse performance = service.getPerformance(WORKSPACE_ID, CAMPAIGN_ID);

        assertThat(performance.stats().asOf()).isEqualTo(asOf);
        assertThat(performance.stats().lastDataDaysAgo()).isEqualTo(1);
        assertThat(performance.stats().stale()).isFalse();
        assertThat(performance.stats().shortWindow().roas()).isEqualByComparingTo("2.00");
        assertThat(performance.stats().longWindow().roas()).isEqualByComparingTo("3.00");
        assertThat(performance.stats().budgetScaleDown()).isEqualTo(76_000);
        assertThat(performance.stats().budgetScaleUp()).isEqualTo(114_000);
        assertThat(performance.healthStatus()).isEqualTo("below_breakeven");
        assertThat(performance.economics().expectedDailyProfit()).isEqualTo(-23_750);
    }

    private static AdCampaign campaign(long budget) {
        Workspace workspace = new Workspace();
        workspace.setId(WORKSPACE_ID);
        Product product = new Product();
        product.setId(PRODUCT_ID);
        Shop shop = new Shop();
        shop.setId(SHOP_ID);
        AdCampaign campaign = new AdCampaign();
        campaign.setId(CAMPAIGN_ID);
        campaign.setWorkspace(workspace);
        campaign.setProduct(product);
        campaign.setShop(shop);
        campaign.setName("GMV Max");
        campaign.setChannelAdType(ChannelAdType.SHOPEE_ADS);
        campaign.setDailyBudget(budget);
        return campaign;
    }

    private static ProductResponse product(Long cost) {
        return new ProductResponse(PRODUCT_ID, "BGN-900", "Bình giữ nhiệt", null, null, null, List.of(), List.of(),
            200_000L, null, cost, 40, "safe", "active", Instant.now(), Instant.now(), null);
    }
}
