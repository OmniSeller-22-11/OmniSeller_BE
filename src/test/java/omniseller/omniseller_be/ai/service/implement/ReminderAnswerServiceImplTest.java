package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.config.AiConfig;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.radar.RadarFixtures;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.ai.service.AiContextAssembler;
import omniseller.omniseller_be.ai.service.AiCostService;
import omniseller.omniseller_be.ai.service.AiGatewayService;
import omniseller.omniseller_be.ai.service.AiInteractionService;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.workspace.AccessFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReminderAnswerServiceImplTest {

    private static final UUID WORKSPACE_ID = RadarFixtures.WORKSPACE_ID;
    private static final UUID MEMBERSHIP_ID = UUID.randomUUID();
    private static final UUID SHOP_A = UUID.randomUUID();
    private static final UUID SHOP_B = UUID.randomUUID();
    private static final Instant NOW = RadarFixtures.NOW;
    private static final Instant TTL_END = NOW.plus(Duration.ofHours(24));

    @Mock
    private AiReminderRepository repository;
    @Mock
    private AiContextAssembler assembler;
    @Mock
    private AiGatewayService gateway;
    @Mock
    private AiInteractionService interactions;
    @Mock
    private FeatureGateService featureGate;
    @Mock
    private AiCostService costs;

    private final List<Boolean> scopedDuringAssembly = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(featureGate.hasFeature(WORKSPACE_ID, "ai")).thenReturn(true);
        when(featureGate.getRemainingAiQuota(WORKSPACE_ID)).thenReturn(20);
        when(assembler.assemble(eq(WORKSPACE_ID), any())).thenAnswer(call -> {
            scopedDuringAssembly.add(WorkspaceAccessHolder.get().isPresent());
            AiInteractionRequest request = call.getArgument(1);
            return AiTestFixtures.context(request.template(), request.selectedText(), List.of());
        });
    }

    @AfterEach
    void tearDown() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void eachRadarCardAsksTheMatchingAiTemplateWithTheRightTarget() {
        UUID campaignId = UUID.randomUUID();
        UUID promotionId = UUID.randomUUID();
        Product product = product("Bình giữ nhiệt 900ml");
        ReminderAnswerServiceImpl service = service(prepare(true, 5, 3));

        AiInteractionRequest ads = service.requestFor(card(ReminderType.ADS_BELOW_BREAKEVEN, "campaign:" + campaignId,
            product, SHOP_A)).orElseThrow();
        assertEquals("ads_advice", ads.template());
        assertEquals(campaignId, ads.campaignId());
        assertEquals(product.getId(), ads.productId());
        assertEquals(SHOP_A, ads.shopId());
        assertEquals("Bình giữ nhiệt 900ml", ads.selectedText());
        assertEquals("Chiến dịch này nên tăng, giảm hay dừng?", ads.userQuestion());

        AiInteractionRequest price = service.requestFor(card(ReminderType.PRICE_BELOW_BREAKEVEN,
            "product:" + product.getId(), product, null)).orElseThrow();
        assertEquals("price_advice", price.template());
        assertEquals("pricing", price.screen());
        assertNull(price.campaignId());

        AiInteractionRequest promo = service.requestFor(card(ReminderType.PROMOTION_NEGATIVE_MARGIN,
            "promotion:" + promotionId, null, SHOP_B)).orElseThrow();
        assertEquals("promo_check", promo.template());
        assertEquals(promotionId, promo.promotionId());
        assertNull(promo.productId());
        assertEquals("Chương trình khuyến mãi đang bị radar cảnh báo lỗ", promo.selectedText());

        AiInteractionRequest listing = service.requestFor(card(ReminderType.LISTING_VIOLATION,
            "product:" + product.getId(), product, SHOP_A)).orElseThrow();
        assertEquals("listing_check", listing.template());
        assertEquals("product_edit", listing.screen());

        assertTrue(service.requestFor(card(ReminderType.STOCK_LOW, "product:" + product.getId(), product, SHOP_A))
            .isEmpty());
        assertTrue(service.requestFor(card(ReminderType.SHOP_SYNC, "shop:" + SHOP_A, null, SHOP_A)).isEmpty());
    }

    @Test
    void prepareWritesAnswersForTopCardsWithinTheBudgetAndSkipsCardsWithoutAPrompt() {
        AiReminder stock = card(ReminderType.STOCK_LOW, "product:x", product("Áo"), SHOP_A);
        AiReminder first = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:a", product("Ấm"), SHOP_A);
        AiReminder second = card(ReminderType.LISTING_VIOLATION, "product:b", product("Bình"), SHOP_A);
        AiReminder third = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:c", product("Cốc"), SHOP_A);
        third.setPreparedUntil(NOW.plus(Duration.ofHours(1)));
        when(repository.findRankedWithProduct(WORKSPACE_ID, ReminderStatus.OPEN))
            .thenReturn(List.of(stock, first, second, third));
        when(gateway.lookupCached(any())).thenReturn(Optional.empty());
        when(gateway.answer(any(), eq(null))).thenReturn(result(false));

        assertEquals(2, service(prepare(true, 5, 2)).prepare(WORKSPACE_ID));

        verify(gateway, times(2)).answer(any(), eq(null));
        verify(costs, times(2)).recordBackground(eq(WORKSPACE_ID), eq("prepare"), any());
        verify(repository).markPrepared(first.getId(), TTL_END);
        verify(repository).markPrepared(second.getId(), TTL_END);
        verify(repository).markPrepared(third.getId(), null);
        verify(repository, never()).markPrepared(eq(stock.getId()), any());
        verifyNoInteractions(interactions);
        verify(featureGate, never()).consumeAiQuota(any());
        assertTrue(scopedDuringAssembly.stream().noneMatch(Boolean::booleanValue));
    }

    @Test
    void cachedAnswerIsReusedWithoutCallingTheModelAgain() {
        AiReminder fresh = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:a", product("Ấm"), SHOP_A);
        AiReminder known = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:b", product("Bình"), SHOP_A);
        known.setPreparedUntil(NOW.plus(Duration.ofHours(3)));
        when(repository.findRankedWithProduct(WORKSPACE_ID, ReminderStatus.OPEN)).thenReturn(List.of(fresh, known));
        when(gateway.lookupCached(any())).thenReturn(Optional.of(result(false)));

        assertEquals(0, service(prepare(true, 5, 3)).prepare(WORKSPACE_ID));

        verify(gateway, never()).answer(any(), any());
        verify(repository).markPrepared(fresh.getId(), TTL_END);
        verify(repository, never()).markPrepared(eq(known.getId()), any());
    }

    @Test
    void ruleBasedFallbackIsNotAdvertisedAsPrepared() {
        AiReminder card = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:a", product("Ấm"), SHOP_A);
        card.setPreparedUntil(NOW.plus(Duration.ofHours(2)));
        when(repository.findRankedWithProduct(WORKSPACE_ID, ReminderStatus.OPEN)).thenReturn(List.of(card));
        when(gateway.lookupCached(any())).thenReturn(Optional.empty());
        when(gateway.answer(any(), eq(null))).thenReturn(result(true));

        service(prepare(true, 5, 3)).prepare(WORKSPACE_ID);

        verify(repository).markPrepared(card.getId(), null);
    }

    @Test
    void oneBrokenCardDoesNotStopTheOthers() {
        AiReminder broken = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:a", product("Ấm"), SHOP_A);
        AiReminder ok = card(ReminderType.LISTING_VIOLATION, "product:b", product("Bình"), SHOP_A);
        when(repository.findRankedWithProduct(WORKSPACE_ID, ReminderStatus.OPEN)).thenReturn(List.of(broken, ok));
        when(assembler.assemble(eq(WORKSPACE_ID), any())).thenAnswer(call -> {
            AiInteractionRequest request = call.getArgument(1);
            if ("price_advice".equals(request.template())) {
                throw new IllegalStateException("product gone");
            }
            return AiTestFixtures.context(request.template(), request.selectedText(), List.of());
        });
        when(gateway.lookupCached(any())).thenReturn(Optional.empty());
        when(gateway.answer(any(), eq(null))).thenReturn(result(false));

        assertEquals(1, service(prepare(true, 5, 3)).prepare(WORKSPACE_ID));

        verify(repository).markPrepared(ok.getId(), TTL_END);
    }

    @Test
    void nothingIsPreparedWhenTheWorkspaceCannotUseAi() {
        when(featureGate.getRemainingAiQuota(WORKSPACE_ID)).thenReturn(0);
        assertEquals(0, service(prepare(true, 5, 3)).prepare(WORKSPACE_ID));

        when(featureGate.getRemainingAiQuota(WORKSPACE_ID)).thenReturn(5);
        when(featureGate.hasFeature(WORKSPACE_ID, "ai")).thenReturn(false);
        assertEquals(0, service(prepare(true, 5, 3)).prepare(WORKSPACE_ID));

        when(featureGate.hasFeature(WORKSPACE_ID, "ai")).thenReturn(true);
        assertEquals(0, service(prepare(false, 5, 3)).prepare(WORKSPACE_ID));

        verifyNoInteractions(repository, gateway);
    }

    @Test
    void openReturnsTheCachedAnswerForTheCardOrNothing() {
        AiReminder card = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:a", product("Ấm"), SHOP_A);
        AiReminder stock = card(ReminderType.STOCK_LOW, "product:b", product("Bình"), SHOP_A);
        when(repository.findWithProduct(card.getId(), WORKSPACE_ID)).thenReturn(Optional.of(card));
        when(repository.findWithProduct(stock.getId(), WORKSPACE_ID)).thenReturn(Optional.of(stock));
        AiInteractionResponse response = mock(AiInteractionResponse.class);
        when(interactions.askCached(eq(WORKSPACE_ID), eq(MEMBERSHIP_ID), any())).thenReturn(Optional.of(response));
        ReminderAnswerServiceImpl service = service(prepare(true, 5, 3));

        assertSame(response, service.open(WORKSPACE_ID, MEMBERSHIP_ID, card.getId()).orElseThrow());
        assertTrue(service.open(WORKSPACE_ID, MEMBERSHIP_ID, stock.getId()).isEmpty());
        verify(interactions, times(1)).askCached(any(), any(), any());
    }

    @Test
    void staffCannotOpenACardOfAnotherShop() {
        AccessFixtures.staff(WORKSPACE_ID, MEMBERSHIP_ID, Set.of(SHOP_A), Map.of());
        AiReminder card = card(ReminderType.PRICE_BELOW_BREAKEVEN, "product:a", product("Ấm"), SHOP_B);
        when(repository.findWithProduct(card.getId(), WORKSPACE_ID)).thenReturn(Optional.of(card));

        assertThrows(ForbiddenException.class,
            () -> service(prepare(true, 5, 3)).open(WORKSPACE_ID, MEMBERSHIP_ID, card.getId()));
        verifyNoInteractions(interactions);
    }

    private ReminderAnswerServiceImpl service(RadarProperties.Prepare prepare) {
        RadarProperties base = RadarFixtures.properties();
        RadarProperties properties = new RadarProperties(base.zone(), base.salesWindowDays(), base.leadTimeDays(),
            base.adsConsecutiveDays(), base.adsWindowDays(), base.defaultMarginPct(), base.minImpact(),
            base.maxProducts(), base.maxListingScans(), base.maxTextLength(), base.tokenWarningDays(),
            base.snoozeDays(), base.confidence(), prepare);
        AiProperties ai = AiTestFixtures.properties("openai", "key", "http://localhost", false, null);
        return new ReminderAnswerServiceImpl(repository, assembler, gateway, interactions, featureGate,
            new PermissionEvaluatorImpl(), AiConfig.loadReminderPrompts(AiTestFixtures.OBJECT_MAPPER), properties, ai,
            costs, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static RadarProperties.Prepare prepare(boolean enabled, int maxCards, int maxGenerations) {
        return new RadarProperties.Prepare(enabled, maxCards, maxGenerations);
    }

    private static AiReminder card(ReminderType type, String targetKey, Product product, UUID shopId) {
        AiReminder card = new AiReminder();
        card.setId(UUID.randomUUID());
        card.setReminderType(type);
        card.setTargetKey(targetKey);
        card.setTargetProduct(product);
        card.setShopId(shopId);
        card.setStatus(ReminderStatus.OPEN);
        card.setTitle("Thẻ radar");
        return card;
    }

    private static Product product(String name) {
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setName(name);
        return product;
    }

    private static AiGatewayResult result(boolean fallback) {
        AiAnswer answer = new AiAnswer("needs_improvement", "Giá đang thấp hơn hoà vốn", List.of(), List.of(),
            List.of(), "medium", List.of(), List.of());
        return new AiGatewayResult(answer, "openai", "gpt-6-luna", "v1", false, fallback, 1, List.of(),
            new AiUsage(10, 10, 0, 100, BigDecimal.ZERO));
    }
}
