package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedOrder;

import java.util.List;

public record OrderImportBatch(
    List<ImportedOrder> orders,
    List<SyncRowError> errors,
    int failedOrders
) {
}
