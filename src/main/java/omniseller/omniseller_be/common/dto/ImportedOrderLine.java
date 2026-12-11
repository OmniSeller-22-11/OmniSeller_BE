package omniseller.omniseller_be.common.dto;

public record ImportedOrderLine(
    String externalItemId,
    String sku,
    String productName,
    int quantity,
    long unitPrice
) {
}
