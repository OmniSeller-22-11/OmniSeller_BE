package omniseller.omniseller_be.common.dto;

public record ImportedProduct(
    String sku,
    String name,
    long price,
    Integer stock,
    String externalItemId,
    String categoryPath
) {
}
