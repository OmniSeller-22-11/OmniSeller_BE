package omniseller.omniseller_be.order.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record ReportSkuSlice(
    int rank,
    UUID productId,
    String sku,
    String name,
    long quantity,
    long gmv,
    BigDecimal sharePct,
    long previousGmv,
    long gmvChange,
    Long profit,
    BigDecimal marginPct
) {
}
