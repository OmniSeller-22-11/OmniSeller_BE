package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.config.ReminderPrompts;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.ai.service.AiContextAssembler;
import omniseller.omniseller_be.ai.service.AiCostService;
import omniseller.omniseller_be.ai.service.AiGatewayService;
import omniseller.omniseller_be.ai.service.AiInteractionService;
import omniseller.omniseller_be.ai.service.ReminderAnswerService;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.product.entity.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ReminderAnswerServiceImpl implements ReminderAnswerService {

    private static final Logger log = LoggerFactory.getLogger(ReminderAnswerServiceImpl.class);
    private static final String AI_FEATURE = "ai";
    private static final String CAMPAIGN_PREFIX = "campaign:";
    private static final String PROMOTION_PREFIX = "promotion:";
    private static final int LABEL_LIMIT = 200;
    private static final String PREPARE_PURPOSE = "prepare";

    private final AiReminderRepository reminderRepository;
    private final AiContextAssembler contextAssembler;
    private final AiGatewayService gatewayService;
    private final AiInteractionService interactionService;
    private final FeatureGateService featureGateService;
    private final PermissionEvaluator permissionEvaluator;
    private final ReminderPrompts prompts;
    private final RadarProperties radarProperties;
    private final AiProperties aiProperties;
    private final AiCostService aiCostService;
    private final Clock clock;

    @Autowired
    public ReminderAnswerServiceImpl(AiReminderRepository reminderRepository,
                                     AiContextAssembler contextAssembler,
                                     AiGatewayService gatewayService,
                                     AiInteractionService interactionService,
                                     FeatureGateService featureGateService,
                                     PermissionEvaluator permissionEvaluator,
                                     ReminderPrompts prompts,
                                     RadarProperties radarProperties,
                                     AiProperties aiProperties,
                                     AiCostService aiCostService) {
        this(reminderRepository, contextAssembler, gatewayService, interactionService, featureGateService,
            permissionEvaluator, prompts, radarProperties, aiProperties, aiCostService, Clock.systemUTC());
    }

    ReminderAnswerServiceImpl(AiReminderRepository reminderRepository,
                              AiContextAssembler contextAssembler,
                              AiGatewayService gatewayService,
                              AiInteractionService interactionService,
                              FeatureGateService featureGateService,
                              PermissionEvaluator permissionEvaluator,
                              ReminderPrompts prompts,
                              RadarProperties radarProperties,
                              AiProperties aiProperties,
                              AiCostService aiCostService,
                              Clock clock) {
        this.reminderRepository = reminderRepository;
        this.contextAssembler = contextAssembler;
        this.gatewayService = gatewayService;
        this.interactionService = interactionService;
        this.featureGateService = featureGateService;
        this.permissionEvaluator = permissionEvaluator;
        this.prompts = prompts;
        this.radarProperties = radarProperties;
        this.aiProperties = aiProperties;
        this.aiCostService = aiCostService;
        this.clock = clock;
    }

    @Override
    public int prepare(UUID workspaceId) {
        RadarProperties.Prepare settings = radarProperties.prepare();
        if (settings == null || !settings.enabled() || ttl().isZero()
            || !featureGateService.hasFeature(workspaceId, AI_FEATURE)
            || featureGateService.getRemainingAiQuota(workspaceId) <= 0) {
            return 0;
        }
        List<AiReminder> cards = reminderRepository.findRankedWithProduct(workspaceId, ReminderStatus.OPEN).stream()
            .filter(card -> prompts.forType(card.getReminderType()).isPresent())
            .limit(settings.maxCards())
            .toList();
        int generated = 0;
        for (AiReminder card : cards) {
            try {
                AiInteractionRequest request = requestFor(card).orElseThrow();
                AiContext context = WorkspaceAccessHolder.asSystem(() -> contextAssembler.assemble(workspaceId, request));
                if (gatewayService.lookupCached(context).isPresent()) {
                    if (card.getPreparedUntil() == null) {
                        mark(card, clock.instant().plus(ttl()));
                    }
                    continue;
                }
                if (generated >= settings.maxGenerations()) {
                    clear(card);
                    continue;
                }
                generated++;
                AiGatewayResult result = gatewayService.answer(context, null);
                aiCostService.recordBackground(workspaceId, PREPARE_PURPOSE, result);
                if (result.fallback()) {
                    clear(card);
                } else {
                    mark(card, clock.instant().plus(ttl()));
                }
            } catch (RuntimeException e) {
                clear(card);
                log.warn("Could not prepare an AI answer for reminder {}: {}", card.getId(), e.getMessage());
            }
        }
        return generated;
    }

    @Override
    public Optional<AiInteractionResponse> open(UUID workspaceId, UUID membershipId, UUID reminderId) {
        AiReminder card = reminderRepository.findWithProduct(reminderId, workspaceId)
            .orElseThrow(() -> new NotFoundException("Reminder not found"));
        permissionEvaluator.requireShop(card.getShopId());
        return requestFor(card).flatMap(request -> interactionService.askCached(workspaceId, membershipId, request));
    }

    Optional<AiInteractionRequest> requestFor(AiReminder card) {
        return prompts.forType(card.getReminderType()).map(prompt -> {
            Product product = card.getTargetProduct();
            String name = product == null ? null : product.getName();
            String label = cut(name == null || name.isBlank() ? prompt.subject() : name);
            return new AiInteractionRequest(product == null ? null : product.getId(), card.getShopId(), label, label,
                prompt.question(), prompt.template(), prompt.screen(), null,
                idAfter(card.getTargetKey(), CAMPAIGN_PREFIX), idAfter(card.getTargetKey(), PROMOTION_PREFIX), null,
                null);
        });
    }

    private void mark(AiReminder card, Instant until) {
        reminderRepository.markPrepared(card.getId(), until);
    }

    private void clear(AiReminder card) {
        if (card.getPreparedUntil() != null) {
            reminderRepository.markPrepared(card.getId(), null);
        }
    }

    private Duration ttl() {
        AiProperties.Cache cache = aiProperties.cache();
        return cache == null || !cache.enabled() || cache.ttlHours() <= 0 ? Duration.ZERO
            : Duration.ofHours(cache.ttlHours());
    }

    private static UUID idAfter(String targetKey, String prefix) {
        if (targetKey == null || !targetKey.startsWith(prefix)) {
            return null;
        }
        try {
            return UUID.fromString(targetKey.substring(prefix.length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String cut(String value) {
        return value.length() <= LABEL_LIMIT ? value : value.substring(0, LABEL_LIMIT);
    }
}
