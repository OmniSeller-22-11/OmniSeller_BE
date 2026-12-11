package omniseller.omniseller_be.ai.service.implement;

import jakarta.persistence.EntityManager;
import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.radar.RadarContext;
import omniseller.omniseller_be.ai.radar.RadarDetector;
import omniseller.omniseller_be.ai.radar.RadarEvidence;
import omniseller.omniseller_be.ai.radar.RadarPreview;
import omniseller.omniseller_be.ai.radar.RadarSignal;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.ai.service.RadarService;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RadarServiceImpl implements RadarService {

    private static final Logger log = LoggerFactory.getLogger(RadarServiceImpl.class);
    private static final String LOCK_PREFIX = "radar:";

    private final List<RadarDetector> detectors;
    private final AiReminderRepository reminderRepository;
    private final OrderService orderService;
    private final ProductService productService;
    private final ShopService shopService;
    private final FeatureGateService featureGateService;
    private final EntityManager entityManager;
    private final RadarProperties properties;
    private final Clock clock;

    @Autowired
    public RadarServiceImpl(List<RadarDetector> detectors,
                            AiReminderRepository reminderRepository,
                            OrderService orderService,
                            ProductService productService,
                            ShopService shopService,
                            FeatureGateService featureGateService,
                            EntityManager entityManager,
                            RadarProperties properties) {
        this(detectors, reminderRepository, orderService, productService, shopService, featureGateService,
            entityManager, properties, Clock.systemUTC());
    }

    RadarServiceImpl(List<RadarDetector> detectors,
                     AiReminderRepository reminderRepository,
                     OrderService orderService,
                     ProductService productService,
                     ShopService shopService,
                     FeatureGateService featureGateService,
                     EntityManager entityManager,
                     RadarProperties properties,
                     Clock clock) {
        this.detectors = List.copyOf(detectors);
        this.reminderRepository = reminderRepository;
        this.orderService = orderService;
        this.productService = productService;
        this.shopService = shopService;
        this.featureGateService = featureGateService;
        this.entityManager = entityManager;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int scan(UUID workspaceId) {
        if (!reminderRepository.tryScanLock(LOCK_PREFIX + workspaceId)) {
            return 0;
        }
        return WorkspaceAccessHolder.asSystem(() -> {
            Instant now = clock.instant();
            RadarPreview found = run(workspaceId, EnumSet.allOf(ReminderType.class), context(workspaceId, now, false));
            return reconcile(workspaceId, merge(found.signals()), found.failed(), now);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public RadarPreview preview(UUID workspaceId, Set<ReminderType> types) {
        return WorkspaceAccessHolder.asSystem(() -> run(workspaceId, types, context(workspaceId, clock.instant(), true)));
    }

    private RadarPreview run(UUID workspaceId, Set<ReminderType> types, RadarContext context) {
        Set<ReminderType> locked = EnumSet.noneOf(ReminderType.class);
        Set<ReminderType> failed = EnumSet.noneOf(ReminderType.class);
        List<RadarSignal> signals = new ArrayList<>();
        for (RadarDetector detector : detectors) {
            if (!types.contains(detector.type())) {
                continue;
            }
            if (!featureGateService.hasFeature(workspaceId, detector.feature())) {
                locked.add(detector.type());
                continue;
            }
            try {
                signals.addAll(detector.detect(context));
            } catch (RuntimeException e) {
                failed.add(detector.type());
                log.warn("Radar detector {} failed for workspace {}: {}", detector.type(), workspaceId, e.getMessage());
            }
        }
        return new RadarPreview(signals, locked, failed, context.products().size(), context.productTotals().size());
    }

    private RadarContext context(UUID workspaceId, Instant now, boolean reportMode) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(properties.zone())));
        return new RadarContext(workspaceId, now, today,
            orderService.getProductSales(workspaceId, properties.salesWindowDays()),
            productService.getProducts(workspaceId, null, PageRequest.of(0, properties.maxProducts())).getContent(),
            shopService.getShops(workspaceId), properties, reportMode);
    }

    static Map<String, List<RadarSignal>> merge(List<RadarSignal> signals) {
        return signals.stream()
            .sorted(Comparator.comparingLong(RadarSignal::score).reversed()
                .thenComparing(signal -> signal.severity().ordinal()))
            .collect(Collectors.groupingBy(RadarSignal::targetKey, LinkedHashMap::new, Collectors.toList()));
    }

    private int reconcile(UUID workspaceId, Map<String, List<RadarSignal>> merged, Set<ReminderType> failed,
                          Instant now) {
        Map<String, List<AiReminder>> existing = reminderRepository
            .findByWorkspaceIdAndTargetKeyIsNotNullAndClearedAtIsNull(workspaceId).stream()
            .collect(Collectors.groupingBy(AiReminder::getTargetKey));
        int created = 0;
        for (Map.Entry<String, List<RadarSignal>> entry : merged.entrySet()) {
            List<AiReminder> cards = existing.getOrDefault(entry.getKey(), List.of());
            existing.remove(entry.getKey());
            AiReminder live = cards.stream().filter(RadarServiceImpl::live).findFirst().orElse(null);
            if (live != null) {
                apply(live, entry.getValue(), now);
                if (live.getStatus() == ReminderStatus.SNOOZED && live.getSnoozedUntil() != null
                    && !live.getSnoozedUntil().isAfter(now)) {
                    live.setStatus(ReminderStatus.OPEN);
                    live.setSnoozedUntil(null);
                }
                reminderRepository.save(live);
            } else if (!cards.isEmpty()) {
                cards.forEach(card -> {
                    card.setLastSeenAt(now);
                    reminderRepository.save(card);
                });
            } else {
                AiReminder card = new AiReminder();
                card.setWorkspace(entityManager.getReference(Workspace.class, workspaceId));
                card.setTargetKey(entry.getKey());
                card.setStatus(ReminderStatus.OPEN);
                card.setCreatedAt(now);
                apply(card, entry.getValue(), now);
                reminderRepository.save(card);
                created++;
            }
        }
        for (List<AiReminder> cards : existing.values()) {
            for (AiReminder card : cards) {
                if (failed.contains(card.getReminderType())) {
                    continue;
                }
                if (live(card)) {
                    card.setStatus(ReminderStatus.RESOLVED);
                    card.setResolvedAt(now);
                    card.setSnoozedUntil(null);
                }
                card.setClearedAt(now);
                reminderRepository.save(card);
            }
        }
        return created;
    }

    private void apply(AiReminder card, List<RadarSignal> signals, Instant now) {
        RadarSignal primary = signals.get(0);
        card.setReminderType(primary.type());
        card.setSeverity(signals.stream().map(RadarSignal::severity).min(Comparator.naturalOrder())
            .orElse(primary.severity()));
        card.setShopId(primary.shopId());
        card.setTargetProduct(primary.productId() == null ? null
            : entityManager.getReference(Product.class, primary.productId()));
        card.setTitle(cut(primary.title(), 200));
        card.setSubtitle(cut(signals.size() > 1
            ? primary.subtitle() + " · thêm " + (signals.size() - 1) + " vấn đề cùng đối tượng"
            : primary.subtitle(), 300));
        card.setSuggestion(cut(primary.suggestion(), 300));
        card.setActionLabel(primary.actionLabel());
        card.setActionPath(cut(primary.actionPath(), 200));
        card.setImpactWeekly(primary.impactWeekly());
        card.setConfidence(primary.confidence());
        card.setScore(primary.score());
        card.setImpactBasis(cut(primary.basis(), 400));
        List<RadarEvidence> evidence = signals.stream().map(RadarSignal::evidence).toList();
        card.setSignals(new ArrayList<>(evidence));
        card.setLastSeenAt(now);
    }

    private static String cut(String value, int limit) {
        return value == null || value.length() <= limit ? value : value.substring(0, limit - 1) + "…";
    }

    private static boolean live(AiReminder card) {
        return card.getStatus() == ReminderStatus.OPEN || card.getStatus() == ReminderStatus.SNOOZED;
    }
}
