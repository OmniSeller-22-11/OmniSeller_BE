package omniseller.omniseller_be.order.dto.response;

public record ReportSkuRemainder(
    int otherSkuCount,
    long otherGmv,
    long otherPreviousGmv,
    long orderAdjustment,
    long previousOrderAdjustment
) {
}
