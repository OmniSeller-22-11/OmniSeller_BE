package omniseller.omniseller_be.order.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReportRawData(
    LocalDate from,
    LocalDate to,
    int days,
    UUID shopId,
    List<ShopInfo> shops,
    List<DailyShopRow> daily,
    List<LineRow> lines,
    List<String> missingFeeTypes
) {

    public record ShopInfo(UUID shopId, String channel, String name) {
    }

    public record DailyShopRow(LocalDate date, UUID shopId, long orders, long gmv, long cancelledOrders,
                               long cancelledGmv) {
    }

    public record LineRow(LocalDate date, UUID shopId, UUID productId, String sku, String name, long units,
                          long revenue, Long profit) {
    }
}
