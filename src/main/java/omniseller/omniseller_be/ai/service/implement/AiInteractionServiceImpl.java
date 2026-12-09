package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiInteraction;
import omniseller.omniseller_be.ai.enums.AiVerdict;
import omniseller.omniseller_be.ai.enums.RiskLevel;
import omniseller.omniseller_be.ai.enums.UserAction;
import omniseller.omniseller_be.ai.mapper.AiInteractionMapper;
import omniseller.omniseller_be.ai.repository.AiInteractionRepository;
import omniseller.omniseller_be.ai.service.AiInteractionService;
import omniseller.omniseller_be.ai.service.AiProviderService;
import omniseller.omniseller_be.common.dto.PageResponse;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class AiInteractionServiceImpl implements AiInteractionService {

    private final AiInteractionRepository aiInteractionRepository;
    private final MembershipRepository membershipRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final AiInteractionMapper mapper;
    private final FeatureGateService featureGateService;
    private final AiProviderService aiProviderService;

    public AiInteractionServiceImpl(AiInteractionRepository aiInteractionRepository,
                                     MembershipRepository membershipRepository,
                                     ProductRepository productRepository,
                                     ShopRepository shopRepository,
                                     AiInteractionMapper mapper,
                                     FeatureGateService featureGateService,
                                     AiProviderService aiProviderService) {
        this.aiInteractionRepository = aiInteractionRepository;
        this.membershipRepository = membershipRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.mapper = mapper;
        this.featureGateService = featureGateService;
        this.aiProviderService = aiProviderService;
    }

    @Override
    public AiInteractionResponse askAi(UUID workspaceId, UUID membershipId, AiInteractionRequest request) {
        Membership membership = membershipRepository.findById(membershipId)
            .orElseThrow(() -> new NotFoundException("Membership not found"));
        Product product = request.productId() == null ? null
            : productRepository.findByIdAndWorkspaceId(request.productId(), workspaceId)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        Shop shop = request.shopId() == null ? null
            : shopRepository.findByIdAndWorkspaceId(request.shopId(), workspaceId)
                .orElseThrow(() -> new NotFoundException("Shop not found"));

        featureGateService.consumeAiQuota(workspaceId);
        try {
            ChatGptAnalysisResult result = aiProviderService.analyzeContent(
                request.selectedText(),
                request.userQuestion(),
                shop != null ? shop.getShopName() : null,
                product != null ? product.getName() : null);
            AiInteraction saved = aiInteractionRepository.save(
                buildInteraction(request, membership, product, shop, result));
            return mapper.toResponse(saved);
        } catch (RuntimeException e) {
            refundQuota(workspaceId, e);
            throw e;
        }
    }

    private AiInteraction buildInteraction(AiInteractionRequest request, Membership membership,
                                           Product product, Shop shop, ChatGptAnalysisResult result) {
        AiInteraction entity = mapper.toEntity(request);
        entity.setMembership(membership);
        entity.setProduct(product);
        entity.setShop(shop);
        entity.setCreatedAt(Instant.now());
        entity.setVerdict(AiVerdict.valueOf(result.verdict().toUpperCase(Locale.ROOT)));
        entity.setRiskLevel(RiskLevel.valueOf(result.riskLevel().toUpperCase(Locale.ROOT)));
        entity.setAiReason(result.reason());
        entity.setAiSuggestion(result.suggestion());
        return entity;
    }

    private void refundQuota(UUID workspaceId, RuntimeException cause) {
        try {
            featureGateService.refundAiQuota(workspaceId);
        } catch (RuntimeException refundFailure) {
            cause.addSuppressed(refundFailure);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AiInteractionResponse> getHistory(UUID membershipId, String search, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<AiInteraction> resultPage;

        if (search != null && !search.isBlank()) {
            resultPage = aiInteractionRepository.searchByMembership(membershipId, search, pageable);
        } else {
            resultPage = aiInteractionRepository.findByMembershipIdOrderByCreatedAtDesc(membershipId, pageable);
        }

        return new PageResponse<>(
            resultPage.getContent().stream().map(mapper::toResponse).toList(),
            resultPage.getNumber(),
            resultPage.getSize(),
            resultPage.getTotalElements(),
            resultPage.getTotalPages()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public AiInteractionResponse getById(UUID id) {
        AiInteraction entity = aiInteractionRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("AI interaction not found"));
        return mapper.toResponse(entity);
    }

    @Override
    @Transactional
    public AiInteractionResponse updateUserAction(UUID id, String userAction) {
        AiInteraction entity = aiInteractionRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("AI interaction not found"));
        entity.setUserAction(UserAction.valueOf(userAction.toUpperCase()));
        return mapper.toResponse(aiInteractionRepository.save(entity));
    }
}
