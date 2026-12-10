package omniseller.omniseller_be.order.service.implement;

import omniseller.omniseller_be.order.config.ReportProperties;
import omniseller.omniseller_be.order.dto.ReportRawData;
import omniseller.omniseller_be.order.dto.response.ReportAnomaly;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportChange;
import omniseller.omniseller_be.order.dto.response.ReportChannelSlice;
import omniseller.omniseller_be.order.dto.response.ReportDailyPoint;
import omniseller.omniseller_be.order.dto.response.ReportSkuRemainder;
import omniseller.omniseller_be.order.dto.response.ReportSkuSlice;
import omniseller.omniseller_be.order.dto.response.ReportTotals;
import omniseller.omniseller_be.order.service.ReportBreakdownCalculator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.ToLongFunction;

@Service
public class ReportBreakdownCalculatorImpl implements ReportBreakdownCalculator {

    static final String METRIC_GMV = "gmv";
    static final String METRIC_ORDERS = "orders";
    static final String DROP = "drop";
    static final String SPIKE = "spike";
    private static final String UNKNOWN_CHANNEL = "unknown";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAD_SCALE = new BigDecimal("1.4826");
    private static final int PERCENT_SCALE = 2;

    private final ReportProperties properties;

    public ReportBreakdownCalculatorImpl(ReportProperties properties) {
        this.properties = properties;
    }

    @Override
    public ReportBreakdownResponse calculate(ReportRawData data) {
        LocalDate from = data.from();
        LocalDate to = data.to();
        LocalDate previousFrom = from.minusDays(data.days());
        LocalDate previousTo = from.minusDays(1);
        Map<UUID, String> channels = new LinkedHashMap<>();
        data.shops().forEach(shop -> channels.put(shop.shopId(), shop.channel()));

        TreeMap<LocalDate, Day> days = new TreeMap<>();
        for (LocalDate date = previousFrom; !date.isAfter(to); date = date.plusDays(1)) {
            days.put(date, new Day());
        }
        Map<String, long[]> channelCurrent = new LinkedHashMap<>();
        Map<String, long[]> channelPrevious = new LinkedHashMap<>();
        for (ReportRawData.DailyShopRow row : data.daily()) {
            Day day = days.get(row.date());
            if (day == null) {
                continue;
            }
            day.orders += row.orders();
            day.gmv += row.gmv();
            day.cancelledOrders += row.cancelledOrders();
            day.cancelledGmv += row.cancelledGmv();
            String channel = channels.getOrDefault(row.shopId(), UNKNOWN_CHANNEL);
            long[] slot = (row.date().isBefore(from) ? channelPrevious : channelCurrent)
                .computeIfAbsent(channel, key -> new long[2]);
            slot[0] += row.gmv();
            slot[1] += row.orders();
        }

        ReportTotals current = totals(days.tailMap(from, true).values());
        ReportTotals previous = totals(days.headMap(from, false).values());
        List<ReportDailyPoint> daily = days.entrySet().stream()
            .map(entry -> new ReportDailyPoint(entry.getKey(), entry.getValue().gmv, entry.getValue().orders,
                average(entry.getValue().gmv, entry.getValue().orders), entry.getValue().cancelledOrders,
                !entry.getKey().isBefore(from)))
            .toList();
        SkuBreakdown skus = skus(data.skus(), current, previous);
        return new ReportBreakdownResponse(from, to, previousFrom, previousTo, data.days(), data.shopId(), current,
            previous, change(current, previous), channelSlices(channelCurrent, channelPrevious, current.gmv()),
            skus.slices(), skus.remainder(), daily, anomalies(daily));
    }

    private static ReportTotals totals(Iterable<Day> values) {
        long gmv = 0;
        long orders = 0;
        long cancelledOrders = 0;
        long cancelledGmv = 0;
        for (Day day : values) {
            gmv += day.gmv;
            orders += day.orders;
            cancelledOrders += day.cancelledOrders;
            cancelledGmv += day.cancelledGmv;
        }
        return new ReportTotals(gmv, orders, average(gmv, orders), cancelledOrders, cancelledGmv);
    }

    private static ReportChange change(ReportTotals current, ReportTotals previous) {
        long gmvChange = current.gmv() - previous.gmv();
        BigDecimal pct = previous.gmv() > 0 ? percent(gmvChange, previous.gmv()) : null;
        long ordersEffect = previous.orders() == 0 ? gmvChange
            : BigDecimal.valueOf(current.orders() - previous.orders())
                .multiply(BigDecimal.valueOf(previous.gmv()))
                .divide(BigDecimal.valueOf(previous.orders()), 0, RoundingMode.HALF_UP)
                .longValueExact();
        return new ReportChange(gmvChange, pct, current.orders() - previous.orders(), current.aov() - previous.aov(),
            ordersEffect, gmvChange - ordersEffect);
    }

    private static List<ReportChannelSlice> channelSlices(Map<String, long[]> current, Map<String, long[]> previous,
                                                          long totalGmv) {
        Map<String, long[]> keys = new LinkedHashMap<>(current);
        previous.keySet().forEach(key -> keys.putIfAbsent(key, new long[2]));
        return keys.keySet().stream()
            .map(channel -> {
                long[] now = current.getOrDefault(channel, new long[2]);
                long before = previous.getOrDefault(channel, new long[2])[0];
                return new ReportChannelSlice(channel, now[0], now[1], share(now[0], totalGmv), before, now[0] - before);
            })
            .sorted(Comparator.comparingLong(ReportChannelSlice::gmv).reversed()
                .thenComparing(ReportChannelSlice::channel))
            .toList();
    }

    private SkuBreakdown skus(List<ReportRawData.SkuRow> rows, ReportTotals current, ReportTotals previous) {
        Map<String, SkuAccumulator> byKey = new LinkedHashMap<>();
        long linesCurrent = 0;
        long linesPrevious = 0;
        for (ReportRawData.SkuRow row : rows) {
            String key = row.productId() != null ? row.productId().toString() : "name:" + Objects.toString(row.name(), "");
            SkuAccumulator sku = byKey.computeIfAbsent(key, ignored -> new SkuAccumulator(row.productId()));
            sku.sku = sku.sku == null ? row.sku() : sku.sku;
            sku.name = sku.name == null ? row.name() : sku.name;
            if (row.current()) {
                sku.quantity += row.quantity();
                sku.revenue += row.revenue();
                linesCurrent += row.revenue();
            } else {
                sku.previousRevenue += row.revenue();
                linesPrevious += row.revenue();
            }
        }
        List<SkuAccumulator> ranked = byKey.values().stream()
            .sorted(Comparator.comparingLong((SkuAccumulator sku) -> sku.revenue).reversed()
                .thenComparing(sku -> Objects.toString(sku.name, "")))
            .toList();
        List<ReportSkuSlice> slices = new ArrayList<>();
        long otherGmv = 0;
        long otherPrevious = 0;
        int otherCount = 0;
        for (SkuAccumulator sku : ranked) {
            if (sku.revenue > 0 && slices.size() < properties.topSkus()) {
                slices.add(new ReportSkuSlice(slices.size() + 1, sku.productId, sku.sku, sku.name, sku.quantity,
                    sku.revenue, share(sku.revenue, current.gmv()), sku.previousRevenue,
                    sku.revenue - sku.previousRevenue));
                continue;
            }
            otherGmv += sku.revenue;
            otherPrevious += sku.previousRevenue;
            if (sku.revenue > 0) {
                otherCount++;
            }
        }
        return new SkuBreakdown(slices, new ReportSkuRemainder(otherCount, otherGmv, otherPrevious,
            current.gmv() - linesCurrent, previous.gmv() - linesPrevious));
    }

    private List<ReportAnomaly> anomalies(List<ReportDailyPoint> daily) {
        List<ReportDailyPoint> window = daily.stream().filter(ReportDailyPoint::current)
            .dropWhile(point -> point.orders() == 0 && point.gmv() == 0)
            .toList();
        if (window.size() - 1 < properties.anomalyMinDays()) {
            return List.of();
        }
        List<ReportAnomaly> anomalies = new ArrayList<>();
        for (ReportDailyPoint point : window) {
            anomaly(point, window, METRIC_GMV, ReportDailyPoint::gmv)
                .or(() -> anomaly(point, window, METRIC_ORDERS, ReportDailyPoint::orders))
                .ifPresent(anomalies::add);
        }
        return anomalies;
    }

    private Optional<ReportAnomaly> anomaly(ReportDailyPoint point, List<ReportDailyPoint> window,
                                                      String metric, ToLongFunction<ReportDailyPoint> value) {
        List<Long> others = window.stream().filter(other -> other != point).map(value::applyAsLong).sorted().toList();
        BigDecimal median = median(others);
        if (median.signum() <= 0) {
            return Optional.empty();
        }
        BigDecimal mad = median(others.stream()
            .map(other -> BigDecimal.valueOf(other).subtract(median).abs())
            .sorted()
            .toList());
        BigDecimal actual = BigDecimal.valueOf(value.applyAsLong(point));
        BigDecimal deviation = actual.subtract(median);
        BigDecimal deviationPct = deviation.multiply(HUNDRED).divide(median, PERCENT_SCALE, RoundingMode.HALF_UP);
        BigDecimal spread = mad.multiply(MAD_SCALE);
        boolean far = spread.signum() == 0 ? deviation.signum() != 0
            : deviation.abs().compareTo(spread.multiply(properties.anomalyThreshold())) >= 0;
        if (!far || deviationPct.abs().compareTo(properties.anomalyMinDeviationPct()) < 0) {
            return Optional.empty();
        }
        return Optional.of(new ReportAnomaly(point.date(), metric, deviation.signum() < 0 ? DROP : SPIKE,
            actual.longValueExact(), median.setScale(0, RoundingMode.HALF_UP).longValueExact(), deviationPct));
    }

    private static BigDecimal median(List<? extends Number> sorted) {
        if (sorted.isEmpty()) {
            return BigDecimal.ZERO;
        }
        int middle = sorted.size() / 2;
        BigDecimal upper = decimal(sorted.get(middle));
        if (sorted.size() % 2 == 1) {
            return upper;
        }
        return decimal(sorted.get(middle - 1)).add(upper).divide(BigDecimal.valueOf(2), PERCENT_SCALE,
            RoundingMode.HALF_UP);
    }

    private static BigDecimal decimal(Number value) {
        return value instanceof BigDecimal decimal ? decimal : BigDecimal.valueOf(value.longValue());
    }

    private static long average(long gmv, long orders) {
        return orders == 0 ? 0 : BigDecimal.valueOf(gmv).divide(BigDecimal.valueOf(orders), 0, RoundingMode.HALF_UP)
            .longValueExact();
    }

    private static BigDecimal share(long part, long total) {
        return total == 0 ? BigDecimal.ZERO.setScale(PERCENT_SCALE) : percent(part, total);
    }

    private static BigDecimal percent(long part, long total) {
        return BigDecimal.valueOf(part).multiply(HUNDRED).divide(BigDecimal.valueOf(total), PERCENT_SCALE,
            RoundingMode.HALF_UP);
    }

    private static final class Day {
        private long orders;
        private long gmv;
        private long cancelledOrders;
        private long cancelledGmv;
    }

    private static final class SkuAccumulator {
        private final UUID productId;
        private String sku;
        private String name;
        private long quantity;
        private long revenue;
        private long previousRevenue;

        private SkuAccumulator(UUID productId) {
            this.productId = productId;
        }
    }

    private record SkuBreakdown(List<ReportSkuSlice> slices, ReportSkuRemainder remainder) {
    }
}
