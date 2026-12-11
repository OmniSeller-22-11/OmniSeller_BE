package omniseller.omniseller_be.shop.service;

import omniseller.omniseller_be.shop.connector.SyncJobDescriptor;
import omniseller.omniseller_be.shop.connector.SyncOutcome;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;
import omniseller.omniseller_be.shop.importer.SyncRowError;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SyncJobStateService {

    Optional<SyncJobDescriptor> load(long jobId);

    List<SyncJobDescriptor> findStaleRunning(Instant heartbeatBefore);

    void markShopSyncing(SyncJobDescriptor job);

    void recordProgress(long jobId, int total, int processed, int failed);

    void complete(SyncJobDescriptor job, SyncOutcome outcome);

    void scheduleRetry(SyncJobDescriptor job, Instant nextRunAt, String message);

    void fail(SyncJobDescriptor job, String message, List<SyncRowError> errors, int failedItems,
              ConnectionStatus shopStatus);
}
