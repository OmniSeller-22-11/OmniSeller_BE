package omniseller.omniseller_be.ai.service.implement;

import jakarta.persistence.EntityManager;
import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.ai.radar.RadarContext;
import omniseller.omniseller_be.ai.radar.RadarDetector;
import omniseller.omniseller_be.ai.radar.RadarFixtures;
import omniseller.omniseller_be.ai.radar.RadarSignal;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.order.dto.response.ProductSalesReport;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static omniseller.omniseller_be.ai.radar.RadarFixtures.NOW;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.TODAY;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.WORKSPACE_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RadarServiceImplTest {

    private static final UUID PRODUCT = UUID.fromString("30000000-0000-0000-0000-000000000001");
    private static final String KEY = "product:" + PRODUCT;

    private final AiReminderRepository repository = mock(AiReminderRepository.class);
    private final OrderService orderService = mock(OrderService.class);
    private final ProductService productService = mock(ProductService.class);
    private final ShopService shopService = mock(ShopService.class);
    private final FeatureGateService featureGateService = mock(FeatureGateService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final List<AiReminder> stored = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(repository.tryScanLock(anyString())).thenReturn(true);
        when(repository.findByWorkspaceIdAndTargetKeyIsNotNullAndClearedAtIsNull(WORKSPACE_ID)).thenReturn(stored);
        when(repository.save(any(AiReminder.class))).thenAnswer(call -> call.getArgument(0));
        when(orderService.getProductSales(eq(WORKSPACE_ID), anyInt()))
            .thenReturn(new ProductSalesReport(TODAY.minusDays(13), TODAY, 14, List.of(), List.of()));
        when(productService.getProducts(eq(WORKSPACE_ID), any(), any())).thenReturn(org.springframework.data.domain.Page.empty());
        when(shopService.getShops(WORKSPACE_ID)).thenReturn(List.of());
        when(featureGateService.hasFeature(eq(WORKSPACE_ID), anyString())).thenReturn(true);
        when(entityManager.getReference(eq(Workspace.class), any())).thenReturn(new Workspace());
        when(entityManager.getReference(eq(Product.class), any())).thenReturn(new Product());
    }

    @Test
    void signalsOnTheSameObjectBecomeOneCardRankedByTheBiggestScore() {
        RadarDetector stock = detector("product", ReminderType.STOCK_LOW, ctx -> List.of(signal(ReminderType.STOCK_LOW,
            Severity.WARNING, 800_000, "0.6")));
        RadarDetector loss = detector("pricing", ReminderType.PRICE_BELOW_BREAKEVEN, ctx -> List.of(
            signal(ReminderType.PRICE_BELOW_BREAKEVEN, Severity.CRITICAL, 600_000, "0.9")));

        int created = service(List.of(stock, loss), NOW).scan(WORKSPACE_ID);

        ArgumentCaptor<AiReminder> saved = ArgumentCaptor.forClass(AiReminder.class);
        verify(repository).save(saved.capture());
        AiReminder card = saved.getValue();
        assertEquals(1, created);
        assertEquals(ReminderType.PRICE_BELOW_BREAKEVEN, card.getReminderType());
        assertEquals(540_000L, card.getScore());
        assertEquals(600_000L, card.getImpactWeekly());
        assertEquals(Severity.CRITICAL, card.getSeverity());
        assertEquals(2, card.getSignals().size());
        assertEquals(ReminderStatus.OPEN, card.getStatus());
        assertEquals(KEY, card.getTargetKey());
    }

    @Test
    void existingOpenCardIsUpdatedInsteadOfDuplicated() {
        AiReminder open = card(ReminderStatus.OPEN);
        stored.add(open);

        int created = service(List.of(lossDetector(900_000)), NOW).scan(WORKSPACE_ID);

        assertEquals(0, created);
        assertEquals(810_000L, open.getScore());
        assertEquals(NOW, open.getLastSeenAt());
        verify(repository, times(1)).save(open);
    }

    @Test
    void dismissedCardStaysClosedWhileTheProblemPersists() {
        AiReminder dismissed = card(ReminderStatus.DISMISSED);
        stored.add(dismissed);

        int created = service(List.of(lossDetector(900_000)), NOW).scan(WORKSPACE_ID);

        assertEquals(0, created);
        assertEquals(ReminderStatus.DISMISSED, dismissed.getStatus());
        assertNull(dismissed.getClearedAt());
    }

    @Test
    void problemThatClearsIsMarkedSoARecurrenceOpensAFreshCard() {
        AiReminder resolved = card(ReminderStatus.RESOLVED);
        stored.add(resolved);

        service(List.of(lossDetector(0)), NOW).scan(WORKSPACE_ID);

        assertEquals(NOW, resolved.getClearedAt());
    }

    @Test
    void openCardResolvesItselfWhenTheSignalDisappears() {
        AiReminder open = card(ReminderStatus.OPEN);
        stored.add(open);

        service(List.of(lossDetector(0)), NOW).scan(WORKSPACE_ID);

        assertEquals(ReminderStatus.RESOLVED, open.getStatus());
        assertEquals(NOW, open.getResolvedAt());
        assertEquals(NOW, open.getClearedAt());
    }

    @Test
    void snoozedCardReopensOnceTheSnoozeEnds() {
        AiReminder snoozed = card(ReminderStatus.SNOOZED);
        snoozed.setSnoozedUntil(NOW.minus(Duration.ofMinutes(1)));
        stored.add(snoozed);

        service(List.of(lossDetector(900_000)), NOW).scan(WORKSPACE_ID);

        assertEquals(ReminderStatus.OPEN, snoozed.getStatus());
        assertNull(snoozed.getSnoozedUntil());
    }

    @Test
    void snoozedCardStaysHiddenBeforeItsTime() {
        AiReminder snoozed = card(ReminderStatus.SNOOZED);
        snoozed.setSnoozedUntil(NOW.plus(Duration.ofDays(2)));
        stored.add(snoozed);

        service(List.of(lossDetector(900_000)), NOW).scan(WORKSPACE_ID);

        assertEquals(ReminderStatus.SNOOZED, snoozed.getStatus());
    }

    @Test
    void failingDetectorKeepsItsCardsInsteadOfResolvingThem() {
        AiReminder open = card(ReminderStatus.OPEN);
        stored.add(open);
        RadarDetector broken = detector("pricing", ReminderType.PRICE_BELOW_BREAKEVEN, ctx -> {
            throw new IllegalStateException("boom");
        });

        service(List.of(broken), NOW).scan(WORKSPACE_ID);

        assertEquals(ReminderStatus.OPEN, open.getStatus());
        assertNull(open.getClearedAt());
    }

    @Test
    void detectorsOutsideThePlanDoNotRun() {
        when(featureGateService.hasFeature(WORKSPACE_ID, "pricing")).thenReturn(false);

        int created = service(List.of(lossDetector(900_000)), NOW).scan(WORKSPACE_ID);

        assertEquals(0, created);
        verify(repository, never()).save(any());
    }

    @Test
    void concurrentScanOfTheSameWorkspaceIsSkipped() {
        when(repository.tryScanLock(anyString())).thenReturn(false);

        assertEquals(0, service(List.of(lossDetector(900_000)), NOW).scan(WORKSPACE_ID));
        verify(orderService, never()).getProductSales(any(), anyInt());
    }

    private RadarDetector lossDetector(long impact) {
        return detector("pricing", ReminderType.PRICE_BELOW_BREAKEVEN, ctx -> impact <= 0 ? List.of()
            : List.of(signal(ReminderType.PRICE_BELOW_BREAKEVEN, Severity.CRITICAL, impact, "0.9")));
    }

    private static AiReminder card(ReminderStatus status) {
        AiReminder card = new AiReminder();
        card.setId(UUID.randomUUID());
        card.setTargetKey(KEY);
        card.setReminderType(ReminderType.PRICE_BELOW_BREAKEVEN);
        card.setSeverity(Severity.CRITICAL);
        card.setStatus(status);
        card.setTitle("old");
        card.setCreatedAt(NOW.minus(Duration.ofDays(3)));
        return card;
    }

    private static RadarSignal signal(ReminderType type, Severity severity, long impact, String confidence) {
        return new RadarSignal(type, severity, KEY, null, PRODUCT, type.toJson(), "sub", "do it", "Xử lý", "/pricing",
            impact, new BigDecimal(confidence), "basis");
    }

    private static RadarDetector detector(String feature, ReminderType type, Function<RadarContext, List<RadarSignal>> body) {
        return new RadarDetector() {
            @Override
            public String feature() {
                return feature;
            }

            @Override
            public ReminderType type() {
                return type;
            }

            @Override
            public List<RadarSignal> detect(RadarContext context) {
                return body.apply(context);
            }
        };
    }

    private RadarServiceImpl service(List<RadarDetector> detectors, Instant now) {
        assertNotNull(RadarFixtures.properties());
        return new RadarServiceImpl(detectors, repository, orderService, productService, shopService, featureGateService,
            entityManager, RadarFixtures.properties(), Clock.fixed(now, ZoneOffset.UTC));
    }
}
