package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiInteraction;
import omniseller.omniseller_be.ai.enums.AiVerdict;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.mapper.AiInteractionMapper;
import omniseller.omniseller_be.ai.repository.AiInteractionRepository;
import omniseller.omniseller_be.ai.service.AiProviderService;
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

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    private AiProviderService aiProviderService;

    private AiInteractionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AiInteractionServiceImpl(aiInteractionRepository, membershipRepository, productRepository,
            shopRepository, mapper, featureGateService, aiProviderService);
    }

    @Test
    void successfulAnswerConsumesOneQuotaAndSavesTheVerdict() {
        AiInteractionRequest request = request(SHOP_ID);
        Shop shop = new Shop();
        shop.setShopName("22.11 Official");
        AiInteractionResponse response = emptyResponse();
        when(membershipRepository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(new Membership()));
        when(shopRepository.findByIdAndWorkspaceId(SHOP_ID, WORKSPACE_ID)).thenReturn(Optional.of(shop));
        when(mapper.toEntity(request)).thenReturn(new AiInteraction());
        when(aiProviderService.analyzeContent("Bình giữ nhiệt", "Ổn chưa?", "22.11 Official", null))
            .thenReturn(new ChatGptAnalysisResult("needs_improvement", "medium", "Thiếu dung tích.", "Bình giữ nhiệt 900ml"));
        when(aiInteractionRepository.save(any(AiInteraction.class))).thenAnswer(call -> call.getArgument(0));
        when(mapper.toResponse(any(AiInteraction.class))).thenReturn(response);

        assertSame(response, service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request));

        verify(featureGateService).consumeAiQuota(WORKSPACE_ID);
        verify(featureGateService, never()).refundAiQuota(any());
        ArgumentCaptor<AiInteraction> saved = ArgumentCaptor.forClass(AiInteraction.class);
        verify(aiInteractionRepository).save(saved.capture());
        assertEquals(AiVerdict.NEEDS_IMPROVEMENT, saved.getValue().getVerdict());
        assertSame(shop, saved.getValue().getShop());
    }

    @Test
    void providerFailureRefundsTheQuotaAndKeepsTheError() {
        AiInteractionRequest request = request(null);
        AiProviderException failure = new AiProviderException(AiProviderException.Reason.TRUNCATED, "finish_reason=length");
        when(membershipRepository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(new Membership()));
        when(aiProviderService.analyzeContent(any(), any(), any(), any())).thenThrow(failure);

        AiProviderException thrown = assertThrows(AiProviderException.class,
            () -> service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request));

        assertSame(failure, thrown);
        verify(featureGateService).consumeAiQuota(WORKSPACE_ID);
        verify(featureGateService).refundAiQuota(WORKSPACE_ID);
        verify(aiInteractionRepository, never()).save(any());
    }

    @Test
    void failedRefundIsAttachedWithoutHidingTheOriginalError() {
        AiInteractionRequest request = request(null);
        AiProviderException failure = new AiProviderException(AiProviderException.Reason.TRANSPORT, "timeout");
        IllegalStateException refundFailure = new IllegalStateException("database down");
        when(membershipRepository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(new Membership()));
        when(aiProviderService.analyzeContent(any(), any(), any(), any())).thenThrow(failure);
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

        verifyNoInteractions(featureGateService, aiProviderService);
    }

    @Test
    void exhaustedQuotaNeverCallsTheProvider() {
        when(membershipRepository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(new Membership()));
        doThrow(new QuotaExceededException("AI quota exceeded")).when(featureGateService).consumeAiQuota(WORKSPACE_ID);

        assertThrows(QuotaExceededException.class, () -> service.askAi(WORKSPACE_ID, MEMBERSHIP_ID, request(null)));

        verifyNoInteractions(aiProviderService);
        verify(featureGateService, never()).refundAiQuota(any());
    }

    private static AiInteractionRequest request(UUID shopId) {
        return new AiInteractionRequest(null, shopId, "Test", "Bình giữ nhiệt", "Ổn chưa?");
    }

    private static AiInteractionResponse emptyResponse() {
        return new AiInteractionResponse(null, null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
