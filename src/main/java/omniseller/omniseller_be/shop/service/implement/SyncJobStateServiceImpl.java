package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.shop.connector.SyncJobDescriptor;
import omniseller.omniseller_be.shop.connector.SyncOutcome;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.entity.SyncJob;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;
import omniseller.omniseller_be.shop.enums.SyncJobStatus;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.importer.SyncRowError;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.repository.SyncImportFileRepository;
import omniseller.omniseller_be.shop.repository.SyncJobRepository;
import omniseller.omniseller_be.shop.service.SyncJobStateService;
import omniseller.omniseller_be.common.event.SyncJobFailedEvent;
import omniseller.omniseller_be.common.event.WorkspaceDataChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional
public class SyncJobStateServiceImpl implements SyncJobStateService {

    private static final String PARTIAL_IMPORT = "Đã nhập %d, bỏ qua %d dòng lỗi";

    private final SyncJobRepository syncJobRepository;
    private final SyncImportFileRepository importFileRepository;
    private final ShopRepository shopRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public SyncJobStateServiceImpl(SyncJobRepository syncJobRepository,
                                   SyncImportFileRepository importFileRepository,
                                   ShopRepository shopRepository,
                                   ApplicationEventPublisher eventPublisher) {
        this.syncJobRepository = syncJobRepository;
        this.importFileRepository = importFileRepository;
        this.shopRepository = shopRepository;
        this.eventPublisher = eventPublisher;
        this.clock = Clock.systemUTC();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SyncJobDescriptor> load(long jobId) {
        return syncJobRepository.findById(jobId).map(this::describe);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SyncJobDescriptor> findStaleRunning(Instant heartbeatBefore) {
        return syncJobRepository.findByStatusAndHeartbeatAtBefore(SyncJobStatus.RUNNING, heartbeatBefore).stream()
            .map(this::describe)
            .toList();
    }

    @Override
    public void markShopSyncing(SyncJobDescriptor job) {
        shopRepository.findById(job.shopId()).ifPresent(shop -> shop.setConnectionStatus(ConnectionStatus.SYNCING));
    }

    @Override
    public void recordProgress(long jobId, int total, int processed, int failed) {
        syncJobRepository.updateProgress(jobId, total, processed, failed, clock.instant(), SyncJobStatus.RUNNING);
    }

    @Override
    public void complete(SyncJobDescriptor job, SyncOutcome outcome) {
        Instant now = clock.instant();
        syncJobRepository.findById(job.jobId()).ifPresent(entity -> {
            entity.setStatus(SyncJobStatus.COMPLETED);
            entity.setTotalItems(outcome.total());
            entity.setProcessedItems(outcome.processed());
            entity.setFailedItems(outcome.failed());
            entity.setErrorDetails(toDetails(outcome.errors()));
            entity.setErrorMessage(outcome.failed() > 0
                ? PARTIAL_IMPORT.formatted(outcome.processed(), outcome.failed())
                : null);
            entity.setHeartbeatAt(null);
            entity.setFinishedAt(now);
        });
        shopRepository.findById(job.shopId()).ifPresent(shop -> {
            shop.setLastSyncedAt(now);
            if (job.source() == SyncSource.API) {
                shop.setConnectionStatus(ConnectionStatus.CONNECTED);
            }
            if (outcome.shopProductCount() != null) {
                shop.setProductCount(outcome.shopProductCount());
            }
        });
        importFileRepository.deleteByJobId(job.jobId());
        eventPublisher.publishEvent(new WorkspaceDataChangedEvent(job.workspaceId(), job.shopId()));
    }

    @Override
    public void scheduleRetry(SyncJobDescriptor job, Instant nextRunAt, String message) {
        syncJobRepository.findById(job.jobId()).ifPresent(entity -> {
            entity.setStatus(SyncJobStatus.RETRYING);
            entity.setNextRunAt(nextRunAt);
            entity.setErrorMessage(message);
            entity.setHeartbeatAt(null);
        });
    }

    @Override
    public void fail(SyncJobDescriptor job, String message, List<SyncRowError> errors, int failedItems,
                     ConnectionStatus shopStatus) {
        syncJobRepository.findById(job.jobId()).ifPresent(entity -> {
            entity.setStatus(SyncJobStatus.FAILED);
            entity.setErrorMessage(message);
            entity.setErrorDetails(toDetails(errors));
            if (failedItems > 0) {
                entity.setFailedItems(failedItems);
            }
            entity.setHeartbeatAt(null);
            entity.setFinishedAt(clock.instant());
        });
        if (shopStatus != null) {
            shopRepository.findById(job.shopId()).ifPresent(shop -> shop.setConnectionStatus(shopStatus));
        }
        importFileRepository.deleteByJobId(job.jobId());
        if (shopStatus != null || job.source() == SyncSource.FILE) {
            eventPublisher.publishEvent(new SyncJobFailedEvent(job.workspaceId(), job.shopId(), job.jobId(),
                job.source().toJson(), job.jobType().toJson(), message));
        }
        if (shopStatus != null) {
            eventPublisher.publishEvent(new WorkspaceDataChangedEvent(job.workspaceId(), job.shopId()));
        }
    }

    private SyncJobDescriptor describe(SyncJob job) {
        Shop shop = job.getShop();
        return new SyncJobDescriptor(
            job.getId(),
            shop.getWorkspace().getId(),
            shop.getId(),
            shop.getChannel(),
            job.getJobType(),
            job.getSource(),
            job.getAttempts() == null ? 0 : job.getAttempts()
        );
    }

    private static List<Map<String, Object>> toDetails(List<SyncRowError> errors) {
        List<Map<String, Object>> details = new ArrayList<>();
        for (SyncRowError error : errors) {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("row", error.row());
            detail.put("message", error.message());
            details.add(detail);
        }
        return details;
    }
}
