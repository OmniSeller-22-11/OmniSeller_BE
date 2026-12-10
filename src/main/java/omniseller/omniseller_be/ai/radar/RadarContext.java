package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.order.dto.response.ProductSales;
import omniseller.omniseller_be.order.dto.response.ProductSalesReport;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public record RadarContext(
    UUID workspaceId,
    Instant now,
    LocalDate today,
    ProductSalesReport sales,
    List<ProductResponse> products,
    List<ShopResponse> shops,
    RadarProperties properties,
    boolean reportMode
) {

    private static final int WEEK_DAYS = 7;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public boolean worthShowing(long impact) {
        return reportMode ? impact > 0 : impact >= properties.minImpact();
    }

    public Map<UUID, ProductTotals> productTotals() {
        Map<UUID, ProductTotals> totals = new LinkedHashMap<>();
        for (ProductSales row : sales.rows()) {
            totals.merge(row.productId(), ProductTotals.of(row), ProductTotals::plus);
        }
        return totals;
    }

    public long units(UUID shopId, UUID productId) {
        return sales.rows().stream()
            .filter(row -> row.productId().equals(productId) && (shopId == null || row.shopId().equals(shopId)))
            .mapToLong(ProductSales::units)
            .sum();
    }

    public long weekly(long periodValue) {
        return Math.round(periodValue * (double) WEEK_DAYS / sales.days());
    }

    public long estimatedProfit(Long profit, long revenue) {
        if (profit != null && profit > 0) {
            return profit;
        }
        return BigDecimal.valueOf(revenue).multiply(properties.defaultMarginPct())
            .divide(HUNDRED, 0, RoundingMode.HALF_UP).longValue();
    }

    public long weeklyShopProfit(UUID shopId) {
        long profit = 0;
        long revenue = 0;
        boolean costed = true;
        for (ProductSales row : sales.rows()) {
            if (!row.shopId().equals(shopId)) {
                continue;
            }
            revenue += row.revenue();
            if (row.profit() == null) {
                costed = false;
            } else {
                profit += row.profit();
            }
        }
        return weekly(costed ? estimatedProfit(profit, revenue) : estimatedProfit(null, revenue));
    }

    public Optional<ShopResponse> shop(UUID shopId) {
        return shops.stream().filter(shop -> shop.id().equals(shopId)).findFirst();
    }

    public Set<String> channelsOf(UUID productId) {
        Set<String> channels = new LinkedHashSet<>();
        sales.rows().stream()
            .filter(row -> row.productId().equals(productId))
            .forEach(row -> shop(row.shopId()).ifPresent(shop -> channels.add(shop.channel())));
        return channels;
    }

    public UUID singleShopOf(UUID productId) {
        Set<UUID> shopIds = new LinkedHashSet<>();
        sales.rows().stream().filter(row -> row.productId().equals(productId)).forEach(row -> shopIds.add(row.shopId()));
        return shopIds.size() == 1 ? shopIds.iterator().next() : null;
    }

    public record ProductTotals(UUID productId, String sku, String name, long units, long revenue, Long profit) {

        static ProductTotals of(ProductSales row) {
            return new ProductTotals(row.productId(), row.sku(), row.name(), row.units(), row.revenue(), row.profit());
        }

        ProductTotals plus(ProductTotals other) {
            return new ProductTotals(productId, sku, name, units + other.units, revenue + other.revenue,
                profit == null || other.profit == null ? null : profit + other.profit);
        }
    }
}
