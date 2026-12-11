package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedAdStat;

import java.util.List;

public record AdsImportBatch(
    List<ImportedAdStat> stats,
    List<SyncRowError> errors,
    int failedRows
) {
}
