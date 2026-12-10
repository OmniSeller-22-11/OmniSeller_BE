package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ads.dto.response.AdCampaignPerformanceResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignStatsResponse;
import omniseller.omniseller_be.ads.dto.response.AdDailyPoint;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.content.dto.response.ContentScanResponse;
import omniseller.omniseller_be.content.service.ContentScanService;
import omniseller.omniseller_be.promotion.dto.response.PromotionResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSimulationResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSkuResult;
import omniseller.omniseller_be.promotion.service.PromotionService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static omniseller.omniseller_be.ai.radar.RadarFixtures.NOW;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_A;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_B;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.TODAY;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.WORKSPACE_ID;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.context;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.product;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.sales;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.shop;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServiceBackedDetectorTest {

    private static final UUID CAMPAIGN = UUID.fromString("40000000-0000-0000-0000-000000000001");
    private static final UUID PRODUCT = UUID.fromString("30000000-0000-0000-0000-000000000001");
    private static final UUID PROMOTION = UUID.fromString("50000000-0000-0000-0000-000000000001");

    private final AdCampaignService adCampaignService = mock(AdCampaignService.class);
    private final PromotionService promotionService = mock(PromotionService.class);
    private final ContentScanService contentScanService = mock(ContentScanService.class);

    @Test
    void campaignBelowBreakevenForThreeDaysCostsTheMissingProfit() {
        campaign(daily(7, 200_000));

        List<RadarSignal> signals = new AdsBelowBreakevenDetector(adCampaignService).detect(emptyContext());

        assertEquals(1, signals.size());
        RadarSignal signal = signals.get(0);
        assertEquals(ReminderType.ADS_BELOW_BREAKEVEN, signal.type());
        assertEquals("campaign:" + CAMPAIGN, signal.targetKey());
        assertEquals(140_000, signal.impactWeekly());
        assertEquals(126_000, signal.score());
        assertTrue(signal.suggestion().contains("70.000đ/ngày"), signal.suggestion());
        assertEquals("/ads?campaign=" + CAMPAIGN, signal.actionPath());
    }

    @Test
    void campaignThatRecoveredYesterdayIsNotFlagged() {
        List<AdDailyPoint> points = daily(7, 200_000);
        AdDailyPoint last = points.get(points.size() - 1);
        points.set(points.size() - 1, new AdDailyPoint(last.date(), 100_000, 300_000, 3, new BigDecimal("3.0")));
        campaign(points);

        assertTrue(new AdsBelowBreakevenDetector(adCampaignService).detect(emptyContext()).isEmpty());
    }

    @Test
    void gapInTheLastDaysBreaksTheStreak() {
        List<AdDailyPoint> points = daily(7, 200_000);
        points.remove(points.size() - 2);
        campaign(points);

        assertTrue(new AdsBelowBreakevenDetector(adCampaignService).detect(emptyContext()).isEmpty());
    }

    @Test
    void promotionWithLosingSkusCostsLossPerOrderTimesWeeklyOrders() {
        when(promotionService.getByWorkspace(WORKSPACE_ID)).thenReturn(List.of(new PromotionResponse(PROMOTION,
            "voucher", "percent", BigDecimal.TEN, null, null, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)),
            List.of(SHOP_A.toString()), "active", NOW, null, 0, 2, 1, 0)));
        when(promotionService.simulateSaved(WORKSPACE_ID, PROMOTION, SHOP_A)).thenReturn(simulation(List.of(
            new PromotionSkuResult(PRODUCT, "SKU-1", "Áo", 100_000, 60_000L, 1, 100_000, 10_000, 5_000L, -5_000L,
                new BigDecimal("-5"), "loss"))));
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Áo", 28, 2_800_000L, 300_000L)), List.of(),
            List.of(), List.of());

        RadarSignal signal = new PromotionMarginDetector(promotionService).detect(context).get(0);

        assertEquals(ReminderType.PROMOTION_NEGATIVE_MARGIN, signal.type());
        assertEquals(70_000, signal.impactWeekly());
        assertEquals(new BigDecimal("0.7"), signal.confidence());
        assertEquals(SHOP_A, signal.shopId());
        assertTrue(signal.title().contains("mã giảm giá"), signal.title());
    }

    @Test
    void endedPromotionsAreSkipped() {
        when(promotionService.getByWorkspace(WORKSPACE_ID)).thenReturn(List.of(new PromotionResponse(PROMOTION,
            "voucher", "percent", BigDecimal.TEN, null, null, NOW.minus(Duration.ofDays(9)), NOW.minus(Duration.ofDays(1)),
            List.of(SHOP_A.toString()), "active", NOW, null, 0, 2, 1, 0)));

        assertTrue(new PromotionMarginDetector(promotionService).detect(emptyContext()).isEmpty());
    }

    @Test
    void criticalListingHitPutsTheProductProfitAtRisk() {
        when(contentScanService.scan(eq(WORKSPACE_ID), any())).thenReturn(new ContentScanResponse(null, "shopee",
            List.of(new ContentRuleHit("medical_claim", "trị dứt điểm", 0, 12, "critical", "title", "Cam kết chữa bệnh",
                null, null, null, "hỗ trợ")), 1, 0, "", true));
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Kem", 140, 14_000_000L, 2_800_000L)),
            List.of(product(PRODUCT, "Kem trị dứt điểm", 200, "")), List.of(shop(SHOP_A, "shopee", "connected", null)),
            List.of());

        RadarSignal signal = new ListingViolationDetector(contentScanService).detect(context).get(0);

        assertEquals(ReminderType.LISTING_VIOLATION, signal.type());
        assertEquals("product:" + PRODUCT, signal.targetKey());
        assertEquals(1_400_000, signal.impactWeekly());
        assertEquals(420_000, signal.score());
        assertTrue(signal.suggestion().contains("hỗ trợ"), signal.suggestion());
    }

    @Test
    void reportModeAlsoScansProductsWithoutSalesOnTheWorkspaceChannels() {
        when(contentScanService.scan(eq(WORKSPACE_ID), any())).thenReturn(new ContentScanResponse(null, "shopee",
            List.of(new ContentRuleHit("medical_claim", "trị dứt điểm", 0, 12, "critical", "title", "Cam kết chữa bệnh",
                null, null, null, "")), 1, 0, "", true));
        List<omniseller.omniseller_be.product.dto.response.ProductResponse> products =
            List.of(product(PRODUCT, "Kem trị dứt điểm", 200, ""));
        List<omniseller.omniseller_be.shop.dto.response.ShopResponse> shops =
            List.of(shop(SHOP_A, "shopee", "connected", null));

        assertTrue(new ListingViolationDetector(contentScanService).detect(context(List.of(), products, shops, List.of()))
            .isEmpty());
        List<RadarSignal> report = new ListingViolationDetector(contentScanService)
            .detect(RadarFixtures.report(List.of(), products, shops));

        assertEquals(1, report.size());
        assertEquals(0, report.get(0).impactWeekly());
        assertTrue(report.get(0).suggestion().contains("Bỏ \"trị dứt điểm\""), report.get(0).suggestion());
    }

    @Test
    void disconnectedOrExpiringShopsAreFlaggedWithTheirWeeklyProfit() {
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Áo", 140, 14_000_000L, 1_400_000L)), List.of(),
            List.of(shop(SHOP_A, "shopee", "needs_reconnect", null),
                shop(SHOP_B, "tiktok_shop", "connected", NOW.plus(Duration.ofDays(3))),
                shop(UUID.randomUUID(), "website", "connected", NOW.plus(Duration.ofDays(60)))),
            List.of());

        List<RadarSignal> signals = new ShopSyncDetector().detect(context);

        assertEquals(2, signals.size());
        assertEquals(700_000, signals.get(0).impactWeekly());
        assertEquals(420_000, signals.get(0).score());
        assertTrue(signals.get(1).title().contains("hết hạn ngày 13/12"), signals.get(1).title());
    }

    private void campaign(List<AdDailyPoint> daily) {
        when(adCampaignService.getByWorkspace(WORKSPACE_ID)).thenReturn(List.of(new AdCampaignResponse(CAMPAIGN, PRODUCT,
            "Áo", SHOP_A, "Shopee", "Áo thun", "search", "sales", 100_000L, TODAY.minusDays(30), null, 0L,
            new BigDecimal("2.0"), new BigDecimal("2.5"), "losing", NOW, null, null, null, TODAY.minusDays(1))));
        when(adCampaignService.getPerformance(WORKSPACE_ID, CAMPAIGN)).thenReturn(new AdCampaignPerformanceResponse(
            new AdCampaignStatsResponse(CAMPAIGN, "Áo thun", PRODUCT, SHOP_A, "search", 100_000, 70_000, 120_000,
                TODAY.minusDays(1), 1, false, null, null),
            daily, null, "losing", null));
    }

    private static List<AdDailyPoint> daily(int days, long gmv) {
        List<AdDailyPoint> points = new ArrayList<>();
        for (int i = days; i >= 1; i--) {
            LocalDate date = TODAY.minusDays(i);
            points.add(new AdDailyPoint(date, 100_000, gmv, 2, new BigDecimal("2.0")));
        }
        return points;
    }

    private static PromotionSimulationResponse simulation(List<PromotionSkuResult> skus) {
        return new PromotionSimulationResponse(SHOP_A, "voucher", "percent", BigDecimal.TEN, null, null, null, 0,
            BigDecimal.TEN, skus, List.of(), skus.size(), 1, 0, 0, null, null, new BigDecimal("5"), null, List.of());
    }

    private static RadarContext emptyContext() {
        return context(List.of(), List.of(), List.of(), List.of());
    }
}
