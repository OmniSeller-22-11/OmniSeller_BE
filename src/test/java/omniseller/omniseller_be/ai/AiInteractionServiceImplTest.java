package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerPatch;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerReason;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerSuggestion;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.request.AiUserActionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiInteraction;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.enums.AiTemplate;
import omniseller.omniseller_be.ai.enums.AiVerdict;
import omniseller.omniseller_be.ai.enums.RiskLevel;
import omniseller.omniseller_be.ai.enums.UserAction;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.mapper.AiAnswerConverter;
import omniseller.omniseller_be.ai.mapper.AiInteractionMapper;
import omniseller.omniseller_be.ai.repository.AiInteractionRepository;
import omniseller.omniseller_be.ai.service.AiContextAssembler;
import omniseller.omniseller_be.ai.service.AiGatewayService;
import omniseller.omniseller_be.ai.service.implement.AiInteractionServiceImpl;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.exception.QuotaExceededException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiInteractionServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID MEMBERSHIP_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final AiContext CONTEXT = AiTestFixtures.context("content_check", "Bình giữ nhiệt", List.of());

    @Mock
    private AiInteractionRepository aiInteractionRepository;
    @Mock
    private MembershipRepository membershipRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private ShopRepository shopRepository;
    @Mock
    private AiInteractionMapper mapper;
    @Mock
    private FeatureGateService featureGateService;
    @Mock
    private AiContextAssembler contextAssembler;
    @Mock
    private AiGatewayService gatewayService;

    private AiInteractionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AiInteractionServiceImpl(aiInteractionRepository, membershipRepository, productRepository,
            shopRepository, mapper, featureGateService, contextAssembler, gatewayService,
            new AiAnswerConverter(AiTestFixtures.OBJECT_MAPPER), new PermissionEvaluatorImpl());
    }

    @Test
    void successfulAnswerConsumesOneQuotaAndStoresTheCardAndUsage() {
        AiInteractionRequest request = request(SHOP_ID);
        Shop shop = new Shop();
        AiInteractionResponse response = emptyResponse();
        givenMembershipAndContext(request);
        when(shopRepository.findByIdAndWorkspaceId(SHOP_ID, WORKSPACE_ID)).thenReturn(Optional.of(shop));
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.empty());
        when(gatewayService.answer(CONTEXT, null)).thenReturn(result(false, false));
        givenSaveAndMapping(request, response);

        assertSame(response, service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request));

        verify(featureGateService).consumeAiQuota(WORKSPACE_ID);
        verify(featureGateService, never()).refundAiQuota(any());
        AiInteraction saved = saved();
        assertEquals(AiVerdict.NEEDS_IMPROVEMENT, saved.getVerdict());
        assertEquals(RiskLevel.MEDIUM, saved.getRiskLevel());
        assertEquals(AiTemplate.CONTENT_CHECK, saved.getTemplate());
        assertEquals(AiConfidence.MEDIUM, saved.getConfidence());
        assertEquals("Tiêu đề nên ngắn hơn", saved.getHeadline());
        assertEquals("Bình giữ nhiệt 900ml", saved.getAiSuggestion());
        assertEquals("gpt-6-luna", saved.getModel());
        assertEquals(812, saved.getPromptTokens());
        assertEquals(new BigDecimal("0.000163"), saved.getCostUsd());
        assertEquals("Tiêu đề nên ngắn hơn", ((Map<?, ?>) saved.getAnswer()).get("headline"));
        assertSame(shop, saved.getShop());
    }

    @Test
    void cachedAnswerIsSavedWithoutUsingQuota() {
        AiInteractionRequest request = request(null);
        givenMembershipAndContext(request);
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.of(result(true, false)));
        givenSaveAndMapping(request, emptyResponse());

        service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request);

        verifyNoInteractions(featureGateService);
        verify(gatewayService, never()).answer(any(), any());
        assertTrue(saved().isCached());
    }

    @Test
    void preparedAnswerOpensOnlyFromTheCacheAndNeverCallsTheModel() {
        AiInteractionRequest request = request(null);
        givenMembershipAndContext(request);
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.of(result(true, false)));
        AiInteractionResponse response = emptyResponse();
        givenSaveAndMapping(request, response);

        assertSame(response, service.askCached(WORKSPACE_ID, MEMBERSHIP_ID, request).orElseThrow());

        verifyNoInteractions(featureGateService);
        verify(gatewayService, never()).answer(any(), any());
        assertTrue(saved().isCached());
    }

    @Test
    void missingPreparedAnswerReturnsNothingWithoutSpendingQuota() {
        AiInteractionRequest request = request(null);
        givenMembershipAndContext(request);
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.empty());

        assertTrue(service.askCached(WORKSPACE_ID, MEMBERSHIP_ID, request).isEmpty());

        verifyNoInteractions(featureGateService);
        verify(gatewayService, never()).answer(any(), any());
        verify(aiInteractionRepository, never()).save(any());
    }

    @Test
    void ruleBasedFallbackIsSavedAndTheQuotaIsReturned() {
        AiInteractionRequest request = request(null);
        givenMembershipAndContext(request);
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.empty());
        when(gatewayService.answer(CONTEXT, null)).thenReturn(result(false, true));
        givenSaveAndMapping(request, emptyResponse());

        service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request);

        verify(featureGateService).consumeAiQuota(WORKSPACE_ID);
        verify(featureGateService).refundAiQuota(WORKSPACE_ID);
        assertTrue(saved().isFallback());
    }

    @Test
    void providerFailureRefundsTheQuotaAndKeepsTheError() {
        AiInteractionRequest request = request(null);
        AiProviderException failure = new AiProviderException(AiProviderException.Reason.TRUNCATED, "finish_reason=length");
        givenMembershipAndContext(request);
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.empty());
        when(gatewayService.answer(CONTEXT, null)).thenThrow(failure);

        AiProviderException thrown = assertThrows(AiProviderException.class,
            () -> service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request));

        assertSame(failure, thrown);
        verify(featureGateService).refundAiQuota(WORKSPACE_ID);
        verify(aiInteractionRepository, never()).save(any());
    }

    @Test
    void failedRefundIsAttachedWithoutHidingTheOriginalError() {
        AiInteractionRequest request = request(null);
        AiProviderException failure = new AiProviderException(AiProviderException.Reason.TRANSPORT, "timeout");
        IllegalStateException refundFailure = new IllegalStateException("database down");
        givenMembershipAndContext(request);
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.empty());
        when(gatewayService.answer(CONTEXT, null)).thenThrow(failure);
        doThrow(refundFailure).when(featureGateService).refundAiQuota(WORKSPACE_ID);

        AiProviderException thrown = assertThrows(AiProviderException.class,
            () -> service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request));

        assertSame(refundFailure, thrown.getSuppressed()[0]);
    }

    @Test
    void unknownShopIsRejectedBeforeAnyQuotaIsUsed() {
        when(membershipRepository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(new Membership()));
        when(shopRepository.findByIdAndWorkspaceId(SHOP_ID, WORKSPACE_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request(SHOP_ID)));

        verifyNoInteractions(featureGateService, gatewayService, contextAssembler);
    }

    @Test
    void exhaustedQuotaNeverCallsTheModel() {
        AiInteractionRequest request = request(null);
        givenMembershipAndContext(request);
        when(gatewayService.lookupCached(CONTEXT)).thenReturn(Optional.empty());
        doThrow(new QuotaExceededException("AI quota exceeded")).when(featureGateService).consumeAiQuota(WORKSPACE_ID);

        assertThrows(QuotaExceededException.class, () -> service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request));

        verify(gatewayService, never()).answer(any(), any());
        verify(featureGateService, never()).refundAiQuota(any());
    }

    @Test
    void dismissStoresTheReasonAndOtherActionsClearIt() {
        UUID id = UUID.randomUUID();
        AiInteraction entity = new AiInteraction();
        when(aiInteractionRepository.findById(id)).thenReturn(Optional.of(entity));
        when(aiInteractionRepository.save(entity)).thenReturn(entity);

        service.updateUserAction(id, new AiUserActionRequest("dismissed", "Không đúng ngữ cảnh"));
        assertEquals(UserAction.DISMISSED, entity.getUserAction());
        assertEquals("Không đúng ngữ cảnh", entity.getDismissReason());

        service.updateUserAction(id, new AiUserActionRequest("APPLIED", "bỏ qua"));
        assertEquals(UserAction.APPLIED, entity.getUserAction());
        assertNull(entity.getDismissReason());
    }

    private void givenMembershipAndContext(AiInteractionRequest request) {
        when(membershipRepository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(new Membership()));
        when(contextAssembler.assemble(WORKSPACE_ID, request)).thenReturn(CONTEXT);
    }

    private void givenSaveAndMapping(AiInteractionRequest request, AiInteractionResponse response) {
        when(mapper.toEntity(request)).thenReturn(new AiInteraction());
        when(aiInteractionRepository.save(any(AiInteraction.class))).thenAnswer(call -> call.getArgument(0));
        when(mapper.toResponse(any(AiInteraction.class))).thenReturn(response);
    }

    private AiInteraction saved() {
        ArgumentCaptor<AiInteraction> saved = ArgumentCaptor.forClass(AiInteraction.class);
        verify(aiInteractionRepository).save(saved.capture());
        return saved.getValue();
    }

    private static AiGatewayResult result(boolean cached, boolean fallback) {
        AiAnswer answer = new AiAnswer("needs_improvement", "Tiêu đề nên ngắn hơn",
            List.of(new AiAnswerReason("Tiêu đề lặp ý.", "selected_text")), List.of(),
            List.of(new AiAnswerSuggestion("Rút gọn", "Giữ thông tin chính.",
                List.of(new AiAnswerPatch("selected_text", "Bình giữ nhiệt", "Bình giữ nhiệt 900ml")), null)),
            "medium", List.of(), List.of());
        return new AiGatewayResult(answer, "openai", "gpt-6-luna", "2026-12-10.1", cached, fallback, 1, List.of(),
            new AiUsage(812, 164, 0, 900, new BigDecimal("0.000163")));
    }

    private static AiInteractionRequest request(UUID shopId) {
        return new AiInteractionRequest(null, shopId, "Test", "Bình giữ nhiệt", "Ổn chưa?", "content_check", null, null, null, null, null, null);
    }

    private static AiInteractionResponse emptyResponse() {
        return new AiInteractionResponse(null, null, null, null, null, null, null, null, null, null, null, null, null,
            null, null, null, null, null, false, false, null, null);
    }
}
