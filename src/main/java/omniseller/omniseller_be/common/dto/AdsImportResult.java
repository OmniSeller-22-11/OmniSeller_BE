package omniseller.omniseller_be.common.dto;

import java.util.List;

public record AdsImportResult(
    int written,
    List<ImportedAdStat> unmatched
) {
}
