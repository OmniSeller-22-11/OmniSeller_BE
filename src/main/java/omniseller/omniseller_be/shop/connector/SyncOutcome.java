package omniseller.omniseller_be.shop.connector;

import omniseller.omniseller_be.shop.importer.SyncRowError;

import java.util.List;

public record SyncOutcome(
    int total,
    int processed,
    int failed,
    List<SyncRowError> errors,
    Integer shopProductCount
) {
}
