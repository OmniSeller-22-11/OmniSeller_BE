package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_A;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_B;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.context;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.product;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.sales;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StockAndLossDetectorTest {

    private static final UUID PRODUCT = UUID.fromString("30000000-0000-0000-0000-000000000001");

    @Test
    void stockThatRunsOutBeforeRestockCostsTheLostDaysOfProfit() {
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Áo", 140, 14_000_000L, 2_800_000L)),
            List.of(product(PRODUCT, "Áo", 30, "")), List.of(), List.of());

        List<RadarSignal> signals = new StockCoverDetector().detect(context);

        assertEquals(1, signals.size());
        RadarSignal signal = signals.get(0);
        assertEquals(ReminderType.STOCK_LOW, signal.type());
        assertEquals("product:" + PRODUCT, signal.targetKey());
        assertEquals(SHOP_A, signal.shopId());
        assertEquals(800_000, signal.impactWeekly());
        assertEquals(480_000, signal.score());
        assertTrue(signal.suggestion().contains("Nhập thêm ít nhất 110 sp"), signal.suggestion());
        assertTrue(signal.basis().contains("thiếu hàng 4 ngày"), signal.basis());
    }

    @Test
    void productLeadTimeOverridesTheDefault() {
        List<omniseller.omniseller_be.order.dto.response.ProductSales> sold =
            List.of(sales(SHOP_A, PRODUCT, "Áo", 140, 14_000_000L, 2_800_000L));

        assertTrue(new StockCoverDetector().detect(context(sold, List.of(RadarFixtures.product(PRODUCT, "Áo", 30, "", 3)),
            List.of(), List.of())).isEmpty());
        RadarSignal slow = new StockCoverDetector().detect(context(sold,
            List.of(RadarFixtures.product(PRODUCT, "Áo", 30, "", 10)), List.of(), List.of())).get(0);

        assertEquals(1_400_000, slow.impactWeekly());
        assertTrue(slow.basis().contains("Nhập hàng mất 10 ngày →"), slow.basis());
        assertTrue(slow.suggestion().contains("140 sp"), slow.suggestion());
    }

    @Test
    void stockCoveringTheLeadTimeRaisesNothing() {
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Áo", 140, 14_000_000L, 2_800_000L)),
            List.of(product(PRODUCT, "Áo", 80, "")), List.of(), List.of());

        assertTrue(new StockCoverDetector().detect(context).isEmpty());
    }

    @Test
    void uncostedProductUsesTheDefaultMarginAndSaysSo() {
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Áo", 140, 14_000_000L, null)),
            List.of(product(PRODUCT, "Áo", 0, "")), List.of(), List.of());

        RadarSignal signal = new StockCoverDetector().detect(context).get(0);

        assertEquals(Severity.CRITICAL, signal.severity());
        assertEquals(700_000, signal.impactWeekly());
        assertTrue(signal.basis().contains("chưa có giá vốn"), signal.basis());
    }

    @Test
    void sellingBelowBreakevenIsWeeklyLossAcrossShops() {
        RadarContext context = context(List.of(
                sales(SHOP_A, PRODUCT, "Áo", 20, 2_000_000L, -300_000L),
                sales(SHOP_B, PRODUCT, "Áo", 8, 800_000L, -120_000L)),
            List.of(), List.of(), List.of());

        RadarSignal signal = new LossSkuDetector().detect(context).get(0);

        assertEquals(ReminderType.PRICE_BELOW_BREAKEVEN, signal.type());
        assertEquals(210_000, signal.impactWeekly());
        assertEquals(new BigDecimal("0.9"), signal.confidence());
        assertEquals(null, signal.shopId());
        assertTrue(signal.suggestion().contains("15.000đ"), signal.suggestion());
    }

    @Test
    void missingFeesLowerTheConfidenceOfALoss() {
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Áo", 20, 2_000_000L, -300_000L)),
            List.of(), List.of(), List.of("payment"));

        assertEquals(new BigDecimal("0.7"), new LossSkuDetector().detect(context).get(0).confidence());
    }

    @Test
    void tinyLossesBelowTheThresholdAreIgnored() {
        RadarContext context = context(List.of(sales(SHOP_A, PRODUCT, "Áo", 2, 200_000L, -10_000L)),
            List.of(), List.of(), List.of());

        assertTrue(new LossSkuDetector().detect(context).isEmpty());
    }
}
