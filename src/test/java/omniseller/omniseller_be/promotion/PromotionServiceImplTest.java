package omniseller.omniseller_be.promotion;

import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.ai.eval.AiEvalContextFactory;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.product.service.implement.PricingServiceImpl;
import omniseller.omniseller_be.product.service.implement.ProfitCalculatorImpl;
import omniseller.omniseller_be.promotion.dto.request.PromotionSimulationRequest;
import omniseller.omniseller_be.promotion.dto.response.PromotionCheck;
import omniseller.omniseller_be.promotion.dto.response.PromotionSimulationResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSkuResult;
import omniseller.omniseller_be.promotion.repository.PromotionRepository;
import omniseller.omniseller_be.promotion.service.implement.PromotionServiceImpl;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PromotionServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();

    private final ProductService productService = mock(ProductService.class);
    private final ShopService shopService = mock(ShopService.class);
    private final FeeScheduleService feeScheduleService = mock(FeeScheduleService.class);
    private final CostProfileService costProfileService = mock(CostProfileService.class);
    private final PromotionRepository promotions = mock(PromotionRepository.class);
    private PromotionServiceImpl service;

    @BeforeEach
    void setUp() {
        when(shopService.getPricingProfile(WORKSPACE_ID, SHOP_ID))
            .thenReturn(new ShopPricingProfile(SHOP_ID, Channel.SHOPEE, ShopType.NORMAL, BusinessEntity.HOUSEHOLD));
        when(feeScheduleService.resolve(any(), any(), any(), any(), any())).thenReturn(new FeeResolution(List.of(
            new FeeLine(FeeType.COMMISSION, new BigDecimal("11"), 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.PAYMENT, new BigDecimal("5"), 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.TAX_VAT, BigDecimal.ONE, 0, null, FeeBase.PRICE, null),
            new FeeLine(FeeType.TAX_PIT, new BigDecimal("0.5"), 0, null, FeeBase.PRICE, null)), List.of()));
        when(productService.getProducts(eq(WORKSPACE_ID), any(), any())).thenReturn(new PageImpl<>(List.of(
            product("BGN-900", 200_000L, 90_000L), product("MKS-01", 29_000L, 15_000L), product("NEW-1", 99_000L, null))));
        when(costProfileService.getByWorkspace(WORKSPACE_ID)).thenReturn(List.of());
        when(promotions.findByWorkspaceId(WORKSPACE_ID)).thenReturn(List.of());
        service = new PromotionServiceImpl(promotions, mock(WorkspaceRepository.class), mock(ShopRepository.class),
            mock(FeatureGateService.class), productService, costProfileService,
            new PricingServiceImpl(shopService, feeScheduleService, new ProfitCalculatorImpl(), new PermissionEvaluatorImpl()),
            AiEvalContextFactory.PROMOTIONS, new PermissionEvaluatorImpl());
    }

    @Test
    void voucherWithMinimumOrderSimulatesTheQualifyingBasketPerSku() {
        PromotionSimulationResponse result = service.simulate(WORKSPACE_ID,
            request("voucher", "fixed", "50000", null, 300_000L, 100, 0L));

        assertThat(result.skus()).extracting(PromotionSkuResult::sku, PromotionSkuResult::unitsPerOrder,
                PromotionSkuResult::discount, PromotionSkuResult::profitBefore, PromotionSkuResult::profitAfter,
                PromotionSkuResult::impact)
            .containsExactly(
                tuple("MKS-01", 11, 50_000L, 98_175L, 48_175L, "good"),
                tuple("BGN-900", 2, 50_000L, 150_000L, 100_000L, "good"),
                tuple("NEW-1", 1, 0L, null, null, "no_cost"));
        assertThat(result.lossSkuCount()).isZero();
        assertThat(result.maxBudget()).isEqualTo(5_000_000L);
        assertThat(result.checks()).extracting(PromotionCheck::code).containsExactly("cost.missing");
    }

    @Test
    void stackedPlatformVoucherTurnsTheCheapSkuRedAndSafeValuesKeepEverySkuAboveZero() {
        PromotionSimulationResponse result = service.simulate(WORKSPACE_ID,
            request("voucher", "percent", "10", 30_000L, null, null, 5_000L));

        PromotionSkuResult cheap = result.skus().getFirst();
        assertThat(cheap.sku()).isEqualTo("MKS-01");
        assertThat(cheap.profitAfter()).isEqualTo(8_925L - 2_900L - 5_000L);
        assertThat(result.safeDiscountValue()).isEqualByComparingTo("13");
        assertThat(result.safeMaxDiscount()).isEqualTo(3_000L);
        assertThat(result.checks()).extracting(PromotionCheck::code).contains("limit.missing");

        PromotionSimulationResponse loss = service.simulate(WORKSPACE_ID,
            request("voucher", "percent", "40", null, null, 50, 0L));
        assertThat(loss.lossSkuCount()).isEqualTo(2);
        assertThat(loss.checks()).extracting(PromotionCheck::code, PromotionCheck::severity)
            .contains(tuple("promo.loss_skus", "critical"), tuple("cap.missing", "warning"));
    }

    @Test
    void flashSaleUsesTheBreakevenPriceForTheSafeDiscount() {
        PromotionSimulationResponse result = service.simulate(WORKSPACE_ID,
            request("flash_sale", "percent", "50", null, null, 100, 0L));

        assertThat(result.skus()).filteredOn(sku -> "loss".equals(sku.impact())).hasSize(2);
        assertThat(result.safeDiscountValue()).isEqualByComparingTo("37");
        assertThat(result.checks()).extracting(PromotionCheck::code).doesNotContain("cap.missing");
    }

    @Test
    void simulatingTwoHundredSkusStaysWellUnderTheInteractiveBudget() {
        List<ProductResponse> catalog = new ArrayList<>();
        for (int index = 0; index < 200; index++) {
            catalog.add(product("SKU-" + index, 50_000L + index * 1_000L, 20_000L + index * 300L));
        }
        when(productService.getProducts(eq(WORKSPACE_ID), any(), any())).thenReturn(new PageImpl<>(catalog));
        PromotionSimulationRequest request = request("voucher", "percent", "15", 40_000L, 150_000L, 100, 0L);
        service.simulate(WORKSPACE_ID, request);

        long started = System.nanoTime();
        PromotionSimulationResponse result = service.simulate(WORKSPACE_ID, request);
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        assertThat(result.skuCount()).isEqualTo(200);
        assertThat(elapsedMs).isLessThan(300);
    }

    private static PromotionSimulationRequest request(String type, String mode, String value, Long cap, Long minOrder,
                                                      Integer limit, Long platformCost) {
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        return new PromotionSimulationRequest(type, mode, new BigDecimal(value), cap, minOrder, limit, platformCost,
            start, start.plus(3, ChronoUnit.DAYS), SHOP_ID, null, null, null);
    }

    private static ProductResponse product(String sku, Long price, Long cost) {
        return new ProductResponse(UUID.nameUUIDFromBytes(sku.getBytes()), sku, sku, null, null, null, List.of(),
            List.of(), price, null, cost, 10, "safe", "active", Instant.now(), Instant.now(), null);
    }
}
