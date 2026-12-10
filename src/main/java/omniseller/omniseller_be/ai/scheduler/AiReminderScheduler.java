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

    @Scheduled(fixedDelayString = "${app.radar.scan-interval-ms}", initialDelayString = "${app.radar.scan-interval-ms}")
    public void scanReminders() {
        for (Workspace workspace : workspaceRepository.findAll()) {
            try {
                int count = aiReminderService.scanAndCreateReminders(workspace.getId());
                if (count > 0) {
                    log.info("Radar opened {} card(s) for workspace {}", count, workspace.getId());
                }
            } catch (RuntimeException e) {
                log.warn("Radar scan failed for workspace {}: {}", workspace.getId(), e.getMessage());
            }
        }
    }
}
