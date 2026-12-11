package omniseller.omniseller_be.order;

import omniseller.omniseller_be.order.config.ReportProperties;
import omniseller.omniseller_be.order.dto.ReportRawData;
import omniseller.omniseller_be.order.dto.response.ReportAnomaly;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportChannelSlice;
import omniseller.omniseller_be.order.dto.response.ReportSkuSlice;
import omniseller.omniseller_be.order.service.implement.ReportBreakdownCalculatorImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReportBreakdownCalculatorImplTest {

    private static final ReportProperties PROPERTIES = new ReportProperties("Asia/Ho_Chi_Minh", 14, 30, 90, 2, 6,
        new BigDecimal("3"), new BigDecimal("40"), new BigDecimal("20"), new BigDecimal("50"), new BigDecimal("80"));
    private static final UUID SHOPEE = UUID.randomUUID();
    private static final UUID TIKTOK = UUID.randomUUID();
    private static final LocalDate TO = LocalDate.of(2026, 12, 10);
    private static final LocalDate FROM = TO.minusDays(6);

    private final ReportBreakdownCalculatorImpl calculator = new ReportBreakdownCalculatorImpl(PROPERTIES);

    @Test
    void ordersAndAverageOrderEffectsAddUpToTheRevenueChange() {
        List<ReportRawData.DailyShopRow> rows = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            rows.add(new ReportRawData.DailyShopRow(FROM.minusDays(7).plusDays(i), SHOPEE, 3, 600_000, 0, 0));
            rows.add(new ReportRawData.DailyShopRow(FROM.plusDays(i), SHOPEE, 4, 700_000, 1, 150_000));
            rows.add(new ReportRawData.DailyShopRow(FROM.plusDays(i), TIKTOK, 1, 333_333, 0, 0));
        }

        ReportBreakdownResponse report = calculator.calculate(data(rows, List.of()));

        assertThat(report.current().gmv()).isEqualTo(7 * 1_033_333L);
        assertThat(report.current().orders()).isEqualTo(35);
        assertThat(report.current().aov()).isEqualTo(206_667);
        assertThat(report.current().cancelledOrders()).isEqualTo(7);
        assertThat(report.previous().gmv()).isEqualTo(4_200_000);
        assertThat(report.change().ordersEffect() + report.change().aovEffect()).isEqualTo(report.change().gmvChange());
        assertThat(report.change().ordersEffect()).isEqualTo(2_800_000);
        assertThat(report.change().gmvChangePct()).isEqualByComparingTo("72.22");
        assertThat(report.channels()).extracting(ReportChannelSlice::channel).containsExactly("shopee", "tiktok_shop");
        assertThat(report.channels().stream().mapToLong(ReportChannelSlice::gmv).sum()).isEqualTo(report.current().gmv());
        assertThat(report.channels().stream().mapToLong(ReportChannelSlice::gmvChange).sum())
            .isEqualTo(report.change().gmvChange());
        assertThat(report.daily()).hasSize(14);
        assertThat(report.daily().stream().filter(point -> point.current()).count()).isEqualTo(7);
    }

    @Test
    void skuSlicesOthersAndOrderAdjustmentAddUpToTheTotal() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        List<ReportRawData.DailyShopRow> rows = List.of(
            new ReportRawData.DailyShopRow(FROM, SHOPEE, 10, 2_050_000, 0, 0),
            new ReportRawData.DailyShopRow(FROM.minusDays(3), SHOPEE, 6, 1_000_000, 0, 0));
        List<ReportRawData.LineRow> skus = List.of(
            line(FROM, SHOPEE, first, "A-1", "Bình giữ nhiệt", 6, 1_200_000, null),
            line(FROM, SHOPEE, second, "B-2", "Cốc sứ", 4, 500_000, null),
            line(FROM, SHOPEE, third, "C-3", "Ống hút", 5, 250_000, null),
            line(FROM, SHOPEE, null, null, "Quà tặng", 1, 50_000, null),
            line(FROM.minusDays(3), SHOPEE, first, "A-1", "Bình giữ nhiệt", 4, 800_000, null),
            line(FROM.minusDays(3), SHOPEE, third, "C-3", "Ống hút", 2, 100_000, null));

        ReportBreakdownResponse report = calculator.calculate(data(rows, skus));

        assertThat(report.skus()).extracting(ReportSkuSlice::sku).containsExactly("A-1", "B-2");
        assertThat(report.skus().getFirst().gmvChange()).isEqualTo(400_000);
        assertThat(report.remainder().otherSkuCount()).isEqualTo(2);
        assertThat(report.remainder().otherGmv()).isEqualTo(300_000);
        assertThat(report.remainder().orderAdjustment()).isEqualTo(50_000);
        long parts = report.skus().stream().mapToLong(ReportSkuSlice::gmv).sum() + report.remainder().otherGmv()
            + report.remainder().orderAdjustment();
        assertThat(parts).isEqualTo(report.current().gmv());
        long previousParts = report.skus().stream().mapToLong(ReportSkuSlice::previousGmv).sum()
            + report.remainder().otherPreviousGmv() + report.remainder().previousOrderAdjustment();
        assertThat(previousParts).isEqualTo(report.previous().gmv());
    }

    @Test
    void flagsADayFarFromTheRestOfThePeriodButNotALevelChangeBetweenPeriods() {
        List<ReportRawData.DailyShopRow> rows = new ArrayList<>();
        long[] gmv = {1_000_000, 1_100_000, 950_000, 1_050_000, 1_000_000, 980_000, 1_020_000, 990_000, 1_010_000,
            200_000, 1_000_000, 2_900_000};
        LocalDate start = TO.minusDays(gmv.length - 1L);
        for (int i = 0; i < gmv.length; i++) {
            rows.add(new ReportRawData.DailyShopRow(start.plusDays(i), SHOPEE, 10, gmv[i], 0, 0));
        }

        ReportBreakdownResponse report = calculator.calculate(data(rows, List.of()));

        assertThat(report.anomalies()).extracting(ReportAnomaly::date)
            .containsExactly(TO.minusDays(2), TO);
        assertThat(report.anomalies()).extracting(ReportAnomaly::direction).containsExactly("drop", "spike");
        assertThat(report.anomalies().getFirst().baseline()).isEqualTo(1_005_000);
        assertThat(report.anomalies().getFirst().deviationPct()).isEqualByComparingTo("-80.10");
    }

    @Test
    void aStepChangeAgainstThePreviousPeriodIsExplainedNotFlagged() {
        List<ReportRawData.DailyShopRow> rows = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            rows.add(new ReportRawData.DailyShopRow(FROM.minusDays(7).plusDays(i), SHOPEE, 5, 1_000_000, 0, 0));
            rows.add(new ReportRawData.DailyShopRow(FROM.plusDays(i), SHOPEE, 10, 2_000_000, 0, 0));
        }

        ReportBreakdownResponse report = calculator.calculate(data(rows, List.of()));

        assertThat(report.anomalies()).isEmpty();
        assertThat(report.change().ordersEffect()).isEqualTo(7_000_000);
        assertThat(report.change().aovEffect()).isZero();
    }

    @Test
    void reportsNoAnomaliesWithoutEnoughHistoryAndHandlesAnEmptyPeriod() {
        List<ReportRawData.DailyShopRow> rows = List.of(
            new ReportRawData.DailyShopRow(TO.minusDays(1), SHOPEE, 2, 400_000, 0, 0),
            new ReportRawData.DailyShopRow(TO, SHOPEE, 9, 4_000_000, 0, 0));

        ReportBreakdownResponse report = calculator.calculate(data(rows, List.of()));
        ReportBreakdownResponse empty = calculator.calculate(data(List.of(), List.of()));

        assertThat(report.anomalies()).isEmpty();
        assertThat(report.change().gmvChangePct()).isNull();
        assertThat(report.change().ordersEffect()).isEqualTo(report.change().gmvChange());
        assertThat(empty.current().aov()).isZero();
        assertThat(empty.channels()).isEmpty();
        assertThat(empty.skus()).isEmpty();
    }

    @Test
    void sumsProfitOnlyFromCostedLinesAndListsLosingSkus() {
        UUID kettle = UUID.randomUUID();
        UUID cup = UUID.randomUUID();
        UUID straw = UUID.randomUUID();
        List<ReportRawData.DailyShopRow> rows = List.of(
            new ReportRawData.DailyShopRow(FROM, SHOPEE, 8, 1_800_000, 0, 0),
            new ReportRawData.DailyShopRow(FROM.plusDays(1), TIKTOK, 2, 300_000, 0, 0),
            new ReportRawData.DailyShopRow(FROM.minusDays(2), SHOPEE, 5, 1_000_000, 0, 0));
        List<ReportRawData.LineRow> lines = List.of(
            line(FROM, SHOPEE, kettle, "K-1", "Ấm siêu tốc", 5, 1_500_000, 300_000L),
            line(FROM, SHOPEE, cup, "C-1", "Cốc sứ", 3, 300_000, -45_000L),
            line(FROM.plusDays(1), TIKTOK, straw, "S-1", "Ống hút", 4, 200_000, null),
            line(FROM.plusDays(1), TIKTOK, cup, "C-1", "Cốc sứ", 1, 100_000, -5_000L),
            line(FROM.minusDays(2), SHOPEE, kettle, "K-1", "Ấm siêu tốc", 4, 1_000_000, 180_000L));

        ReportBreakdownResponse report = calculator.calculate(data(rows, lines));

        assertThat(report.current().profit()).isEqualTo(250_000);
        assertThat(report.current().itemRevenue()).isEqualTo(2_100_000);
        assertThat(report.current().costedRevenue()).isEqualTo(1_900_000);
        assertThat(report.current().profitCoveragePct()).isEqualByComparingTo("90.48");
        assertThat(report.previous().profit()).isEqualTo(180_000);
        assertThat(report.change().profitChange()).isEqualTo(70_000);
        assertThat(report.channels()).extracting(ReportChannelSlice::profit).containsExactly(255_000L, -5_000L);
        assertThat(report.lossSkuCount()).isEqualTo(1);
        assertThat(report.lossSkus()).singleElement().satisfies(sku -> {
            assertThat(sku.sku()).isEqualTo("C-1");
            assertThat(sku.profit()).isEqualTo(-50_000);
            assertThat(sku.marginPct()).isEqualByComparingTo("-12.50");
        });
        assertThat(report.skus().getFirst().profit()).isEqualTo(300_000);
        assertThat(report.skus()).extracting(ReportSkuSlice::sku).containsExactly("K-1", "C-1");
        assertThat(report.remainder().otherSkuCount()).isEqualTo(1);
        assertThat(report.daily().stream().filter(point -> point.date().equals(FROM)).findFirst().orElseThrow().profit())
            .isEqualTo(255_000);
    }

    private static ReportRawData.LineRow line(LocalDate date, UUID shopId, UUID productId, String sku, String name,
                                              long units, long revenue, Long profit) {
        return new ReportRawData.LineRow(date, shopId, productId, sku, name, units, revenue, profit);
    }

    private static ReportRawData data(List<ReportRawData.DailyShopRow> rows, List<ReportRawData.LineRow> lines) {
        return new ReportRawData(FROM, TO, 7, null, List.of(
            new ReportRawData.ShopInfo(SHOPEE, "shopee", "Shopee Chính"),
            new ReportRawData.ShopInfo(TIKTOK, "tiktok_shop", "TikTok Shop")), rows, lines, List.of());
    }
}
