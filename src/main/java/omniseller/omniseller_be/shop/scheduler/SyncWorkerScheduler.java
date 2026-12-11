package omniseller.omniseller_be.shop.scheduler;

import omniseller.omniseller_be.shop.service.SyncEngineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.sync.worker", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SyncWorkerScheduler {

    private static final Logger log = LoggerFactory.getLogger(SyncWorkerScheduler.class);

    private final SyncEngineService syncEngineService;

    public SyncWorkerScheduler(SyncEngineService syncEngineService) {
        this.syncEngineService = syncEngineService;
    }

    @Scheduled(fixedDelayString = "${app.sync.worker.poll-interval-ms}",
        initialDelayString = "${app.sync.worker.poll-interval-ms}")
    public void runDueJobs() {
        int executed = syncEngineService.runDueJobs();
        if (executed > 0) {
            log.info("Sync worker executed {} job(s)", executed);
        }
    }

    @Scheduled(fixedDelayString = "${app.sync.worker.stale-check-interval-ms}",
        initialDelayString = "${app.sync.worker.stale-check-interval-ms}")
    public void recoverStaleJobs() {
        syncEngineService.recoverStaleJobs();
    }
}
