package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.connector.ChannelConnector;
import omniseller.omniseller_be.shop.connector.SyncJobContext;
import omniseller.omniseller_be.shop.connector.SyncJobDescriptor;
import omniseller.omniseller_be.shop.connector.SyncOutcome;
import omniseller.omniseller_be.shop.connector.SyncPermanentException;
import omniseller.omniseller_be.shop.connector.SyncReconnectRequiredException;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.repository.SyncJobQueueRepository;
import omniseller.omniseller_be.shop.service.SyncEngineService;
import omniseller.omniseller_be.shop.service.SyncJobStateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class SyncEngineServiceImpl implements SyncEngineService {

    private static final Logger log = LoggerFactory.getLogger(SyncEngineServiceImpl.class);
    private static final String CONNECTOR_UNAVAILABLE =
        "Kênh này chưa có kết nối API được cấp quyền. Hãy dùng Nhập file từ Seller Center.";
    private static final String RETRY_SCHEDULED = "Lỗi tạm thời ở lần thử %d. Hệ thống sẽ tự thử lại sau %d phút.";
    private static final String RETRIES_EXHAUSTED = "Đồng bộ thất bại sau %d lần thử. Hãy thử lại sau ít phút.";

    private final SyncJobQueueRepository queueRepository;
    private final SyncJobStateService stateService;
    private final List<ChannelConnector> connectors;
    private final SyncProperties properties;
    private final Clock clock;

    @Autowired
    public SyncEngineServiceImpl(SyncJobQueueRepository queueRepository,
                                 SyncJobStateService stateService,
                                 List<ChannelConnector> connectors,
                                 SyncProperties properties) {
        this(queueRepository, stateService, connectors, properties, Clock.systemUTC());
    }

    SyncEngineServiceImpl(SyncJobQueueRepository queueRepository,
                          SyncJobStateService stateService,
                          List<ChannelConnector> connectors,
                          SyncProperties properties,
                          Clock clock) {
        this.queueRepository = queueRepository;
        this.stateService = stateService;
        this.connectors = List.copyOf(connectors);
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public int runDueJobs() {
        int executed = 0;
        while (executed < properties.worker().batchSize()) {
            Optional<Long> claimed = queueRepository.claimNextDue();
            if (claimed.isEmpty()) {
                break;
            }
            stateService.load(claimed.get()).ifPresent(this::execute);
            executed++;
        }
        return executed;
    }

    @Override
    public int recoverStaleJobs() {
        Instant cutoff = clock.instant().minus(Duration.ofMinutes(properties.worker().staleAfterMinutes()));
        List<SyncJobDescriptor> stale = stateService.findStaleRunning(cutoff);
        for (SyncJobDescriptor job : stale) {
            log.warn("Sync job {} stopped sending heartbeats, rescheduling", job.jobId());
            handleTransientFailure(job);
        }
        return stale.size();
    }

    void execute(SyncJobDescriptor job) {
        Optional<ChannelConnector> connector = connectors.stream()
            .filter(candidate -> candidate.supports(job.source(), job.channel(), job.jobType()))
            .findFirst();
        if (connector.isEmpty()) {
            stateService.fail(job, CONNECTOR_UNAVAILABLE, List.of(), 0, null);
            return;
        }
        if (job.source() == SyncSource.API) {
            stateService.markShopSyncing(job);
        }
        try {
            SyncOutcome outcome = connector.get().run(new SyncJobContext(job,
                (total, processed, failed) -> stateService.recordProgress(job.jobId(), total, processed, failed)));
            stateService.complete(job, outcome);
        } catch (SyncReconnectRequiredException ex) {
            stateService.fail(job, ex.getMessage(), List.of(), 0, ConnectionStatus.NEEDS_RECONNECT);
        } catch (SyncPermanentException ex) {
            stateService.fail(job, ex.getMessage(), ex.errors(), ex.failedItems(), failureStatus(job));
        } catch (RuntimeException ex) {
            log.warn("Sync job {} failed on attempt {}", job.jobId(), job.attempts(), ex);
            handleTransientFailure(job);
        }
    }

    private void handleTransientFailure(SyncJobDescriptor job) {
        List<Integer> backoff = properties.retry().backoffMinutes();
        int attempt = Math.max(1, job.attempts());
        if (attempt <= backoff.size()) {
            int delayMinutes = backoff.get(attempt - 1);
            stateService.scheduleRetry(job, clock.instant().plus(Duration.ofMinutes(delayMinutes)),
                RETRY_SCHEDULED.formatted(attempt, delayMinutes));
            return;
        }
        stateService.fail(job, RETRIES_EXHAUSTED.formatted(attempt), List.of(), 0, failureStatus(job));
    }

    private static ConnectionStatus failureStatus(SyncJobDescriptor job) {
        return job.source() == SyncSource.API ? ConnectionStatus.SYNC_ERROR : null;
    }
}
