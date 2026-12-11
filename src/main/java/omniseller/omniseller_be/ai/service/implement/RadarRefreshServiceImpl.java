package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.ai.service.RadarRefreshService;
import omniseller.omniseller_be.ai.service.ReminderAnswerService;
import omniseller.omniseller_be.common.event.WorkspaceDataChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RadarRefreshServiceImpl implements RadarRefreshService {

    private static final Logger log = LoggerFactory.getLogger(RadarRefreshServiceImpl.class);

    private final AiReminderService aiReminderService;
    private final ReminderAnswerService reminderAnswerService;
    private final Map<UUID, Boolean> running = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> pending = new ConcurrentHashMap<>();

    public RadarRefreshServiceImpl(AiReminderService aiReminderService, ReminderAnswerService reminderAnswerService) {
        this.aiReminderService = aiReminderService;
        this.reminderAnswerService = reminderAnswerService;
    }

    @Async
    @Override
    public void prepareLater(UUID workspaceId) {
        refresh(workspaceId, false);
    }

    @Async
    @Override
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDataChanged(WorkspaceDataChangedEvent event) {
        refresh(event.workspaceId(), true);
    }

    void refresh(UUID workspaceId, boolean scan) {
        if (running.putIfAbsent(workspaceId, Boolean.TRUE) != null) {
            pending.merge(workspaceId, scan, Boolean::logicalOr);
            return;
        }
        boolean scanNext = scan;
        try {
            while (true) {
                run(workspaceId, scanNext);
                Boolean again = pending.remove(workspaceId);
                if (again == null) {
                    break;
                }
                scanNext = again;
            }
        } finally {
            running.remove(workspaceId);
        }
    }

    private void run(UUID workspaceId, boolean scan) {
        if (scan) {
            try {
                aiReminderService.scanAndCreateReminders(workspaceId);
            } catch (RuntimeException e) {
                log.warn("Radar refresh scan failed for workspace {}: {}", workspaceId, e.getMessage());
            }
        }
        try {
            int prepared = reminderAnswerService.prepare(workspaceId);
            if (prepared > 0) {
                log.info("AI prepared {} answer(s) for workspace {} right after new data", prepared, workspaceId);
            }
        } catch (RuntimeException e) {
            log.warn("Preparing AI answers failed for workspace {}: {}", workspaceId, e.getMessage());
        }
    }
}
