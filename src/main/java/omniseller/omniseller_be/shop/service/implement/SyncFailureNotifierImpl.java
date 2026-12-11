package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.common.event.SyncJobFailedEvent;
import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.service.MailService;
import omniseller.omniseller_be.shop.config.SyncFailureEmailTemplate;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.service.SyncFailureNotifier;
import omniseller.omniseller_be.workspace.service.WorkspaceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class SyncFailureNotifierImpl implements SyncFailureNotifier {

    private static final Logger log = LoggerFactory.getLogger(SyncFailureNotifierImpl.class);
    private static final String FILE_SOURCE = "file";
    private static final String STORES_PATH = "/stores";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final ShopRepository shopRepository;
    private final WorkspaceService workspaceService;
    private final MailService mailService;
    private final SyncFailureEmailTemplate template;
    private final SyncProperties properties;
    private final Clock clock;

    @Autowired
    public SyncFailureNotifierImpl(ShopRepository shopRepository,
                                   WorkspaceService workspaceService,
                                   MailService mailService,
                                   SyncFailureEmailTemplate template,
                                   SyncProperties properties) {
        this(shopRepository, workspaceService, mailService, template, properties, Clock.systemUTC());
    }

    SyncFailureNotifierImpl(ShopRepository shopRepository,
                            WorkspaceService workspaceService,
                            MailService mailService,
                            SyncFailureEmailTemplate template,
                            SyncProperties properties,
                            Clock clock) {
        this.shopRepository = shopRepository;
        this.workspaceService = workspaceService;
        this.mailService = mailService;
        this.template = template;
        this.properties = properties;
        this.clock = clock;
    }

    @Async
    @Override
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onSyncFailed(SyncJobFailedEvent event) {
        SyncProperties.Alert alert = properties.alert();
        if (alert == null || !alert.enabled() || !mailService.configured()) {
            return;
        }
        Optional<Shop> shop = shopRepository.findById(event.shopId());
        List<String> owners = workspaceService.ownerEmails(event.workspaceId());
        if (shop.isEmpty() || owners.isEmpty()) {
            return;
        }
        Instant now = clock.instant();
        if (shopRepository.claimSyncAlert(event.shopId(), now, now.minus(Duration.ofHours(alert.cooldownHours()))) == 0) {
            return;
        }
        Map<String, String> values = Map.of(
            "shop", shop.get().getShopName(),
            "channel", template.channels().getOrDefault(shop.get().getChannel().toJson(), shop.get().getChannel().toJson()),
            "job", (FILE_SOURCE.equals(event.source()) ? template.fileJobs() : template.jobs())
                .getOrDefault(event.jobType(), event.jobType()),
            "time", TIME.withZone(ZoneId.of(properties.fileImport().zone())).format(now),
            "message", event.message() == null || event.message().isBlank() ? "Sàn chưa trả dữ liệu" : event.message(),
            "link", alert.frontendUrl() + STORES_PATH);
        for (String owner : owners) {
            boolean sent = mailService.send(new MailMessage(owner, fill(template.subject(), values, false),
                fill(template.html(), values, true), fill(template.text(), values, false),
                "sync-failed-" + event.jobId() + "-" + owner.hashCode()));
            if (!sent) {
                log.warn("Could not email the sync failure of job {} to an owner of workspace {}", event.jobId(),
                    event.workspaceId());
            }
        }
    }

    private static String fill(String text, Map<String, String> values, boolean html) {
        String result = text;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String value = html ? HtmlUtils.htmlEscape(entry.getValue(), "UTF-8") : entry.getValue();
            result = result.replace("{{" + entry.getKey() + "}}", value);
        }
        return result;
    }
}
