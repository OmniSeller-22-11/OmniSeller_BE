package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.order.dto.response.ProductSales;
import omniseller.omniseller_be.order.dto.response.ProductSalesReport;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class RadarFixtures {

    public static final UUID WORKSPACE_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    public static final UUID SHOP_A = UUID.fromString("20000000-0000-0000-0000-00000000000a");
    public static final UUID SHOP_B = UUID.fromString("20000000-0000-0000-0000-00000000000b");
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    public static final Instant NOW = Instant.parse("2026-12-10T03:00:00Z");

    private RadarFixtures() {
    }

    public static RadarProperties properties() {
        return new RadarProperties("Asia/Ho_Chi_Minh", 14, 7, 3, 7, BigDecimal.TEN, 10_000, 1000, 40, 20_000, 7,
            List.of(1, 3, 7), new RadarProperties.Confidence(new BigDecimal("0.9"), new BigDecimal("0.7"),
                new BigDecimal("0.7"), new BigDecimal("0.6"), new BigDecimal("0.9"), new BigDecimal("0.7"),
                new BigDecimal("0.3"), new BigDecimal("0.3"), new BigDecimal("0.6"), new BigDecimal("0.4"),
                new BigDecimal("0.3")), new RadarProperties.Prepare(true, 5, 3));
    }

    public static RadarContext context(List<ProductSales> sales, List<ProductResponse> products, List<ShopResponse> shops,
                                       List<String> missingFees) {
        return new RadarContext(WORKSPACE_ID, NOW, TODAY,
            new ProductSalesReport(TODAY.minusDays(13), TODAY, 14, sales, missingFees), products, shops, properties(),
            false);
    }

    public static RadarContext report(List<ProductSales> sales, List<ProductResponse> products, List<ShopResponse> shops) {
        return new RadarContext(WORKSPACE_ID, NOW, TODAY,
            new ProductSalesReport(TODAY.minusDays(13), TODAY, 14, sales, List.of()), products, shops, properties(), true);
    }

    public static ProductSales sales(UUID shopId, UUID productId, String name, long units, long revenue, Long profit) {
        return new ProductSales(shopId, productId, "SKU-" + name, name, units, revenue, profit);
    }

    public static ProductResponse product(UUID id, String name, int stock, String description, Integer leadTimeDays) {
        return new ProductResponse(id, "SKU-" + name, name, description, null, null, List.of(), List.of(), 100_000L,
            null, 60_000L, stock, "safe", "active", NOW, NOW, leadTimeDays);
    }

    public static ProductResponse product(UUID id, String name, int stock, String description) {
        return new ProductResponse(id, "SKU-" + name, name, description, null, null, List.of(), List.of(), 100_000L,
            null, 60_000L, stock, "safe", "active", NOW, NOW, null);
    }

    public static ShopResponse shop(UUID id, String channel, String status, Instant tokenExpiresAt) {
        return new ShopResponse(id, channel, "Shop " + channel, null, status, NOW, 3, tokenExpiresAt);
    }
}
