package omniseller.omniseller_be.order.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReportBreakdownResponse(
    LocalDate from,
    LocalDate to,
    LocalDate previousFrom,
    LocalDate previousTo,
    int days,
    UUID shopId,
    ReportTotals current,
    ReportTotals previous,
    ReportChange change,
    List<ReportChannelSlice> channels,
    List<ReportSkuSlice> skus,
    ReportSkuRemainder remainder,
    List<ReportSkuSlice> lossSkus,
    int lossSkuCount,
    List<String> missingFeeTypes,
    List<ReportDailyPoint> daily,
    List<ReportAnomaly> anomalies
) {
}
