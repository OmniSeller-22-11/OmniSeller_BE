package omniseller.omniseller_be.order.dto;

import java.util.List;

public record LineProfits(
    List<ReportRawData.LineRow> lines,
    List<String> missingFeeTypes
) {
}
