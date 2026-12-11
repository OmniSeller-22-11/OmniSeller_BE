package omniseller.omniseller_be.order.dto.response;

import java.math.BigDecimal;

public record ReportChannelSlice(
    String channel,
    long gmv,
    long orders,
    BigDecimal sharePct,
    long previousGmv,
    long gmvChange,
    long profit,
    long previousProfit
) {
}
