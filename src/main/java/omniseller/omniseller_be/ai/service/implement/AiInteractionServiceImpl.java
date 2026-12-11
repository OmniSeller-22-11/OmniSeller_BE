package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerPatch;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerReason;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerSuggestion;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.gateway.AiStreamListener;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.request.AiUserActionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiInteraction;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.enums.AiTemplate;
import omniseller.omniseller_be.ai.enums.AiVerdict;
import omniseller.omniseller_be.ai.enums.RiskLevel;
import omniseller.omniseller_be.ai.enums.UserAction;
import omniseller.omniseller_be.ai.mapper.AiAnswerConverter;
import omniseller.omniseller_be.ai.mapper.AiInteractionMapper;
import omniseller.omniseller_be.ai.repository.AiInteractionRepository;
import omniseller.omniseller_be.ai.service.AiContextAssembler;
import omniseller.omniseller_be.ai.service.AiGatewayService;
import omniseller.omniseller_be.ai.service.AiInteractionService;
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
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AiInteractionServiceImpl implements AiInteractionService {

    private static final int HEADLINE_COLUMN_LENGTH = 200;

    private final AiInteractionRepository aiInteractionRepository;
    private final MembershipRepository membershipRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final AiInteractionMapper mapper;
    private final FeatureGateService featureGateService;
    private final AiContextAssembler contextAssembler;
    private final AiGatewayService gatewayService;
    private final AiAnswerConverter answerConverter;
    private final PermissionEvaluator permissionEvaluator;

    public AiInteractionServiceImpl(AiInteractionRepository aiInteractionRepository,
                                    MembershipRepository membershipRepository,
                                    ProductRepository productRepository,
                                    ShopRepository shopRepository,
                                    AiInteractionMapper mapper,
                                    FeatureGateService featureGateService,
                                    AiContextAssembler contextAssembler,
                                    AiGatewayService gatewayService,
                                    AiAnswerConverter answerConverter,
                                    PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.aiInteractionRepository = aiInteractionRepository;
        this.membershipRepository = membershipRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.mapper = mapper;
        this.featureGateService = featureGateService;
        this.contextAssembler = contextAssembler;
        this.gatewayService = gatewayService;
        this.answerConverter = answerConverter;
    }

    @Override
    public AiInteractionResponse askAi(UUID workspaceId, UUID membershipId, AiInteractionRequest request) {
        return askAi(workspaceId, membershipId, request, null);
    }

    @Override
    public AiInteractionResponse askAi(UUID workspaceId, UUID membershipId, AiInteractionRequest request,
                                       AiStreamListener listener) {
        Target target = target(workspaceId, membershipId, request);
        Membership membership = target.membership();
        Product product = target.product();
        Shop shop = target.shop();
        AiContext context = contextAssembler.assemble(workspaceId, request);

        Optional<AiGatewayResult> cached = gatewayService.lookupCached(context);
        if (cached.isPresent()) {
            return save(request, membership, product, shop, context, cached.get());
        }

        featureGateService.consumeAiQuota(workspaceId);
        try {
            AiGatewayResult result = gatewayService.answer(context, listener);
            AiInteractionResponse response = save(request, membership, product, shop, context, result);
            if (result.fallback()) {
                refundQuota(workspaceId, null);
            }
            return response;
        } catch (RuntimeException e) {
            refundQuota(workspaceId, e);
            throw e;
        }
    }

    @Override
    public Optional<AiInteractionResponse> askCached(UUID workspaceId, UUID membershipId,
                                                     AiInteractionRequest request) {
        Target target = target(workspaceId, membershipId, request);
        AiContext context = contextAssembler.assemble(workspaceId, request);
        return gatewayService.lookupCached(context)
            .map(result -> save(request, target.membership(), target.product(), target.shop(), context, result));
    }

    private Target target(UUID workspaceId, UUID membershipId, AiInteractionRequest request) {
        Membership membership = membershipRepository.findById(membershipId)
            .orElseThrow(() -> new NotFoundException("Membership not found"));
        permissionEvaluator.requireShop(request.shopId());
        Product product = request.productId() == null ? null
            : productRepository.findByIdAndWorkspaceId(request.productId(), workspaceId)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        Shop shop = request.shopId() == null ? null
            : shopRepository.findByIdAndWorkspaceId(request.shopId(), workspaceId)
                .orElseThrow(() -> new NotFoundException("Shop not found"));
        return new Target(membership, product, shop);
    }

    private record Target(Membership membership, Product product, Shop shop) {
    }

    private AiInteractionResponse save(AiInteractionRequest request, Membership membership, Product product,
                                       Shop shop, AiContext context, AiGatewayResult result) {
        return mapper.toResponse(aiInteractionRepository.save(
            buildInteraction(request, membership, product, shop, context, result)));
    }

    private AiInteraction buildInteraction(AiInteractionRequest request, Membership membership, Product product,
                                           Shop shop, AiContext context, AiGatewayResult result) {
        AiAnswer answer = result.answer();
        AiInteraction entity = mapper.toEntity(request);
        entity.setMembership(membership);
        entity.setProduct(product);
        entity.setShop(shop);
        entity.setCreatedAt(Instant.now());
        entity.setTemplate(AiTemplate.fromJson(context.template()).orElse(AiTemplate.GENERAL_QA));
        entity.setScreen(context.screen());
        entity.setVerdict(AiVerdict.valueOf(answer.verdict().toUpperCase(Locale.ROOT)));
        entity.setRiskLevel(riskFor(entity.getVerdict()));
        entity.setHeadline(truncate(answer.headline(), HEADLINE_COLUMN_LENGTH));
        entity.setAiReason(legacyReason(answer));
        entity.setAiSuggestion(legacySuggestion(answer));
        entity.setAnswer(answerConverter.toMap(answer));
        entity.setContextSnapshot(answerConverter.toMap(context));
        entity.setConfidence(AiConfidence.fromJson(answer.confidence()).orElse(AiConfidence.LOW));
        entity.setPromptVersion(result.promptVersion());
        entity.setProvider(result.provider());
        entity.setModel(result.model());
        entity.setPromptTokens(result.usage().promptTokens());
        entity.setCompletionTokens(result.usage().completionTokens());
        entity.setReasoningTokens(result.usage().reasoningTokens());
        entity.setLatencyMs((int) Math.min(Integer.MAX_VALUE, result.usage().latencyMs()));
        entity.setCostUsd(result.usage().costUsd());
        entity.setAttempts(result.attempts());
        entity.setCached(result.cached());
        entity.setFallback(result.fallback());
        entity.setValidationFlags(result.flags());
        return entity;
    }

    private static RiskLevel riskFor(AiVerdict verdict) {
        return switch (verdict) {
            case OK -> RiskLevel.LOW;
            case NEEDS_IMPROVEMENT -> RiskLevel.MEDIUM;
            case RISKY -> RiskLevel.HIGH;
        };
    }

    private static String legacyReason(AiAnswer answer) {
        String reasons = answer.reasons().stream().map(AiAnswerReason::text).collect(Collectors.joining(" "));
        return reasons.isBlank() ? answer.headline() : answer.headline() + ". " + reasons;
    }

    private static String legacySuggestion(AiAnswer answer) {
        return answer.suggestions().stream()
            .map(AiInteractionServiceImpl::suggestionText)
            .findFirst()
            .orElse(null);
    }

    private static String suggestionText(AiAnswerSuggestion suggestion) {
        return suggestion.patch().stream()
            .map(AiAnswerPatch::to)
            .findFirst()
            .orElse(suggestion.rationale());
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private void refundQuota(UUID workspaceId, RuntimeException cause) {
        try {
            featureGateService.refundAiQuota(workspaceId);
        } catch (RuntimeException refundFailure) {
            if (cause != null) {
                cause.addSuppressed(refundFailure);
            }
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
    public AiInteractionResponse updateUserAction(UUID id, AiUserActionRequest request) {
        AiInteraction entity = aiInteractionRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("AI interaction not found"));
        UserAction action = UserAction.valueOf(request.action().toUpperCase(Locale.ROOT));
        entity.setUserAction(action);
        entity.setDismissReason(action == UserAction.DISMISSED ? blankToNull(request.reason()) : null);
        entity.setActionAt(Instant.now());
        return mapper.toResponse(aiInteractionRepository.save(entity));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
