package omniseller.omniseller_be.ai.scheduler;

import omniseller.omniseller_be.ai.service.AiCostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AiBudgetScheduler {

    private static final Logger log = LoggerFactory.getLogger(AiBudgetScheduler.class);

    private final AiCostService aiCostService;

    public AiBudgetScheduler(AiCostService aiCostService) {
        this.aiCostService = aiCostService;
    }

    @Scheduled(fixedDelayString = "${app.ai.budget.check-interval-ms}", initialDelayString = "${app.ai.budget.check-interval-ms}")
    public void checkBudget() {
        try {
            int sent = aiCostService.checkBudget();
            if (sent > 0) {
                log.info("AI budget alert sent to {} admin(s)", sent);
            }
        } catch (RuntimeException e) {
            log.warn("AI budget check failed: {}", e.getMessage());
        }
    }
}
