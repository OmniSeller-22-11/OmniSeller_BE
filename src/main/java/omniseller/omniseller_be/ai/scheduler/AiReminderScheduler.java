package omniseller.omniseller_be.ai.scheduler;

import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AiReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(AiReminderScheduler.class);

    private final AiReminderService aiReminderService;
    private final WorkspaceRepository workspaceRepository;

    public AiReminderScheduler(AiReminderService aiReminderService,
                                WorkspaceRepository workspaceRepository) {
        this.aiReminderService = aiReminderService;
        this.workspaceRepository = workspaceRepository;
    }

    @Scheduled(fixedDelay = 900000)
    public void scanReminders() {
        for (Workspace workspace : workspaceRepository.findAll()) {
            int count = aiReminderService.scanAndCreateReminders(workspace.getId());
            log.info("Scanned reminders for workspace {}, created {} new reminders", workspace.getId(), count);
        }
    }
}
