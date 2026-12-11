package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedProduct;

import java.util.List;

public record ProductImportBatch(
    List<ImportedProduct> products,
    List<SyncRowError> errors,
    int failedRows
) {
}
