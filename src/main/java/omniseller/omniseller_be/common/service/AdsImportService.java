package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.dto.AdsImportResult;
import omniseller.omniseller_be.common.dto.ImportedAdStat;

import java.util.List;
import java.util.UUID;

public interface AdsImportService {

    AdsImportResult upsertDailyStats(UUID shopId, List<ImportedAdStat> stats);
}
