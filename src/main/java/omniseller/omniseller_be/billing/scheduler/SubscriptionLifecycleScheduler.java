package omniseller.omniseller_be.billing.scheduler;

import omniseller.omniseller_be.billing.config.BillingProperties;
import omniseller.omniseller_be.billing.service.SubscriptionLifecycleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

@Component
@ConditionalOnProperty(prefix = "app.billing.lifecycle", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SubscriptionLifecycleScheduler {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionLifecycleScheduler.class);

    private final SubscriptionLifecycleService lifecycleService;
    private final BillingProperties properties;

    public SubscriptionLifecycleScheduler(SubscriptionLifecycleService lifecycleService, BillingProperties properties) {
        this.lifecycleService = lifecycleService;
        this.properties = properties;
    }

    @Scheduled(cron = "${app.billing.lifecycle.cron}", zone = "${app.billing.zone}")
    public void run() {
        int changed = lifecycleService.advance(LocalDate.now(ZoneId.of(properties.zone())));
        int expired = lifecycleService.expireStaleOrders();
        if (changed > 0 || expired > 0) {
            log.info("Billing lifecycle moved {} subscription(s), expired {} payment link(s)", changed, expired);
        }
    }
}
