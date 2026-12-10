package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.dto.context.AiFinding;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.service.implement.AiContextAssemblerImpl;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.FeatureNotAvailableException;
import omniseller.omniseller_be.order.dto.response.ShopOrderStatsResponse;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.product.config.ListingRulesConfig;
import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.product.service.implement.ListingCheckServiceImpl;
import omniseller.omniseller_be.promotion.service.PromotionService;
import omniseller.omniseller_be.ai.service.implement.AiFallbackAnswerFactoryImpl;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import omniseller.omniseller_be.shop.service.ShopService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiContextAssemblerTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();

    private final ProductService productService = mock(ProductService.class);
    private final PricingService pricingService = mock(PricingService.class);
    private final CostProfileService costProfileService = mock(CostProfileService.class);
    private final ShopService shopService = mock(ShopService.class);
    private final OrderService orderService = mock(OrderService.class);
    private final AdCampaignService adCampaignService = mock(AdCampaignService.class);
    private final PromotionService promotionService = mock(PromotionService.class);
    private AiContextAssemblerImpl assembler;

    @BeforeEach
    void setUp() {
        assembler = new AiContextAssemblerImpl(productService, pricingService, costProfileService, shopService,
            orderService, adCampaignService, promotionService,
            new ListingCheckServiceImpl(productService, ListingRulesConfig.load(AiTestFixtures.OBJECT_MAPPER)),
            AiTestFixtures.SCANNER, AiTestFixtures.GUARDRAILS,
            AiTestFixtures.properties("ollama", null, "http://localhost", false, "target"), AiTestFixtures.REPORT);
        when(shopService.getPricingProfile(WORKSPACE_ID, SHOP_ID)).thenReturn(
            new ShopPricingProfile(SHOP_ID, Channel.SHOPEE, ShopType.NORMAL, BusinessEntity.HOUSEHOLD));
    }

    @Test
    void combinesProductOrdersAndCalculatorFactsForAShop() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(90_000L));
        when(costProfileService.getByProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(List.of());
        when(orderService.getShopOrderStats(WORKSPACE_ID, SHOP_ID, 30))
            .thenReturn(new ShopOrderStatsResponse(30, 120, 24_000_000, 90, 10, 30));
        when(pricingService.calculate(eq(WORKSPACE_ID), any())).thenReturn(pricing(200_000, 57_000, 230_000L, List.of()),
            pricing(230_000, 83_100, null, List.of()));

        AiContext context = assembler.assemble(WORKSPACE_ID, request("price_advice", "Giá 200.000đ ổn chưa?"));

        Map<String, BigDecimal> facts = context.facts().stream()
            .collect(Collectors.toMap(AiFact::key, AiFact::value));
        assertThat(context.template()).isEqualTo("price_advice");
        assertThat(context.confidenceCeiling()).isEqualTo("high");
        assertThat(facts).containsEntry("product.price", BigDecimal.valueOf(200_000))
            .containsEntry("pricing.contribution_margin", BigDecimal.valueOf(57_000))
            .containsEntry("pricing.price_for_target_margin", BigDecimal.valueOf(230_000))
            .containsEntry("pricing.profit_gain_at_target_price", BigDecimal.valueOf(26_100))
            .containsEntry("orders.delivered_rate_pct", new BigDecimal("90.00"))
            .containsEntry("orders.cancelled_rate_pct", new BigDecimal("8.33"));
        assertThat(context.patchFields()).contains("product.price", "selected_text");
        assertThat(context.objects().get("shop")).containsEntry("channel", "shopee");
        ArgumentCaptor<PricingRequest> requests = ArgumentCaptor.forClass(PricingRequest.class);
        verify(pricingService, times(2)).calculate(eq(WORKSPACE_ID), requests.capture());
        assertThat(requests.getAllValues().getFirst().deliveredRatePct()).isEqualByComparingTo("90.00");
        assertThat(requests.getAllValues().getFirst().targetMarginPct()).isEqualByComparingTo("10");
    }

    @Test
    void lowersConfidenceWhenCostFeesOrHistoryAreMissing() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(null));
        when(orderService.getShopOrderStats(WORKSPACE_ID, SHOP_ID, 30))
            .thenReturn(new ShopOrderStatsResponse(30, 3, 600_000, 2, 0, 5));

        AiContext context = assembler.assemble(WORKSPACE_ID, request(null, "Tiêu đề chính hãng 100% ổn chưa?"));

        assertThat(context.template()).isEqualTo("general_qa");
        assertThat(context.confidenceCeiling()).isEqualTo("low");
        assertThat(context.notes()).anyMatch(note -> note.contains("giá vốn"))
            .anyMatch(note -> note.contains("5 ngày"));
        assertThat(context.ruleHits()).extracting(hit -> hit.code()).containsExactly("shopee.authenticity_claim");
        assertThat(context.facts()).noneMatch(fact -> fact.key().startsWith("pricing."));
    }

    @Test
    void titleLimitFollowsTheShopChannel() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(null));
        when(orderService.getShopOrderStats(WORKSPACE_ID, SHOP_ID, 30))
            .thenReturn(new ShopOrderStatsResponse(30, 0, 0, 0, 0, 0));
        String longTitle = "Áo thun nam cotton ".repeat(8);

        AiContext shopee = assembler.assemble(WORKSPACE_ID, request(null, longTitle));
        when(shopService.getPricingProfile(WORKSPACE_ID, SHOP_ID)).thenReturn(
            new ShopPricingProfile(SHOP_ID, Channel.TIKTOK_SHOP, ShopType.NORMAL, BusinessEntity.HOUSEHOLD));
        AiContext tiktok = assembler.assemble(WORKSPACE_ID, request(null, longTitle));

        assertThat(shopee.fact("text.title_limit").orElseThrow().value()).isEqualByComparingTo("120");
        assertThat(tiktok.fact("text.title_limit").orElseThrow().value()).isEqualByComparingTo("255");
        assertThat(new AiFallbackAnswerFactoryImpl(AiTestFixtures.GUARDRAILS).build(shopee).headline())
            .contains("vượt giới hạn tiêu đề 120");
        assertThat(new AiFallbackAnswerFactoryImpl(AiTestFixtures.GUARDRAILS).build(tiktok).headline())
            .doesNotContain("vượt giới hạn tiêu đề");
    }

    @Test
    void skipsLockedProductDataAndRejectsUnknownTemplates() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID))
            .thenThrow(new FeatureNotAvailableException("locked"));
        when(orderService.getShopOrderStats(WORKSPACE_ID, SHOP_ID, 30))
            .thenReturn(new ShopOrderStatsResponse(30, 0, 0, 0, 0, 0));

        AiContext context = assembler.assemble(WORKSPACE_ID, request(null, "Ổn chưa?"));

        assertThat(context.objects()).doesNotContainKey("product");
        assertThat(context.notes()).anyMatch(note -> note.contains("dữ liệu sản phẩm"));
        assertThatThrownBy(() -> assembler.assemble(WORKSPACE_ID, request("magic", "Ổn chưa?")))
            .isInstanceOf(BadRequestException.class);
    }

    @Test
    void missingFeeRowsAreReportedAsLowConfidence() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(90_000L));
        when(costProfileService.getByProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(List.of());
        when(orderService.getShopOrderStats(WORKSPACE_ID, SHOP_ID, 30))
            .thenReturn(new ShopOrderStatsResponse(30, 120, 24_000_000, 90, 10, 30));
        when(pricingService.calculate(eq(WORKSPACE_ID), any()))
            .thenReturn(pricing(200_000, 57_000, null, List.of(FeeType.COMMISSION)));

        AiContext context = assembler.assemble(WORKSPACE_ID, request("price_advice", "Ổn chưa?"));

        assertThat(context.confidenceCeiling()).isEqualTo("low");
        assertThat(context.notes()).anyMatch(note -> note.contains("commission"));
    }

    @Test
    void priceFindingsCarryAVerdictFloorOnlyForPriceTemplates() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(null));
        when(orderService.getShopOrderStats(WORKSPACE_ID, SHOP_ID, 30))
            .thenReturn(new ShopOrderStatsResponse(30, 120, 24_000_000, 90, 10, 30));

        AiContext price = assembler.assemble(WORKSPACE_ID, request("price_advice", "Giá 200.000đ ổn chưa?"));
        AiContext listing = assembler.assemble(WORKSPACE_ID, request("listing_check", "Bình giữ nhiệt 900ml"));

        assertThat(price.findings()).extracting(AiFinding::code, AiFinding::verdictFloor)
            .containsExactly(tuple("cost.missing", "needs_improvement"));
        assertThat(listing.findings()).extracting(AiFinding::code, AiFinding::verdictFloor)
            .contains(tuple("cost.missing", null), tuple("images.too_few", "needs_improvement"),
                tuple("title.too_short", "needs_improvement"));
        assertThat(listing.facts()).extracting(AiFact::key)
            .contains("listing.score_total", "listing.title_max", "listing.image_count");
        assertThat(price.facts()).extracting(AiFact::key).doesNotContain("listing.score_total");
    }

    @Test
    void lossAfterAdsIsACriticalFindingWithARiskyFloor() {
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(90_000L));
        when(costProfileService.getByProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(List.of());
        when(orderService.getShopOrderStats(WORKSPACE_ID, SHOP_ID, 30))
            .thenReturn(new ShopOrderStatsResponse(30, 120, 24_000_000, 90, 10, 30));
        ProfitBreakdown losing = new ProfitBreakdown(200_000, 90_000, List.of(), 43_000, 10_000, 0, 0, 57_000,
            new BigDecimal("28.50"), 70_000, -13_000, new BigDecimal("-6.50"), BigDecimal.ONE, new BigDecimal("3.51"),
            new BigDecimal("3.51"));
        when(pricingService.calculate(eq(WORKSPACE_ID), any()))
            .thenReturn(new PricingResponse(losing, List.of(), 143_000L, BigDecimal.TEN, null, null, null));

        AiContext context = assembler.assemble(WORKSPACE_ID, request("price_advice", "Giá 200.000đ ổn chưa?"));

        assertThat(context.findings()).extracting(AiFinding::code, AiFinding::severity, AiFinding::verdictFloor)
            .containsExactly(tuple("price.loss_after_ads", "critical", "risky"));
        assertThat(context.facts()).extracting(AiFact::key)
            .contains("pricing.ad_cost_per_order", "pricing.profit_after_ads", "pricing.price_headroom");
    }

    private static AiInteractionRequest request(String template, String selected) {
        return new AiInteractionRequest(PRODUCT_ID, SHOP_ID, "Bình giữ nhiệt • Shopee", selected, "Ổn chưa?", template,
            "product_edit", null, null, null, null, null);
    }

    private static ProductResponse product(Long cost) {
        return new ProductResponse(PRODUCT_ID, "BGN-900", "Bình giữ nhiệt 900ml", "Mô tả", "Nhà cửa", null,
            List.of("a.jpg"), List.of(), 200_000L, null, cost, 40, "safe", "active", Instant.now(), Instant.now(), null);
    }

    private static PricingResponse pricing(long price, long margin, Long targetPrice, List<FeeType> missing) {
        ProfitBreakdown breakdown = new ProfitBreakdown(price, 90_000, List.of(), 43_000, 10_000, 0, 0, margin,
            new BigDecimal("28.50"), 0, margin, new BigDecimal("28.50"), BigDecimal.ONE, new BigDecimal("3.51"),
            new BigDecimal("3.51"));
        return new PricingResponse(breakdown, missing, 143_000L, BigDecimal.TEN, targetPrice, new BigDecimal("5.41"),
            new BigDecimal("5.41"));
    }
}
