package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerMetric;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.dto.gateway.AiCompletion;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.gateway.AiPrompt;
import omniseller.omniseller_be.ai.dto.gateway.AiStreamListener;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.service.AiAnswerCache;
import omniseller.omniseller_be.ai.service.AiAnswerValidator;
import omniseller.omniseller_be.ai.service.AiCompletionParser;
import omniseller.omniseller_be.ai.service.AiFallbackAnswerFactory;
import omniseller.omniseller_be.ai.service.AiGatewayService;
import omniseller.omniseller_be.ai.service.AiPromptBuilder;
import omniseller.omniseller_be.ai.service.AiProviderService;
import omniseller.omniseller_be.ai.support.HeadlineStreamExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

@Service
public class AiGatewayServiceImpl implements AiGatewayService {

    private static final Logger log = LoggerFactory.getLogger(AiGatewayServiceImpl.class);
    private static final int MAX_ATTEMPTS = 2;
    private static final String VERDICT_OK = "ok";
    private static final String FLAG_NOT_CONFIGURED = "provider_not_configured";
    private static final String FLAG_RULE_OVERRIDE = "rule_override";

    private final AiProviderService provider;
    private final AiPromptBuilder promptBuilder;
    private final AiCompletionParser completionParser;
    private final AiAnswerValidator validator;
    private final AiFallbackAnswerFactory fallbackFactory;
    private final AiAnswerCache cache;
    private final ObjectMapper objectMapper;

    public AiGatewayServiceImpl(AiProviderService provider,
                                AiPromptBuilder promptBuilder,
                                AiCompletionParser completionParser,
                                AiAnswerValidator validator,
                                AiFallbackAnswerFactory fallbackFactory,
                                AiAnswerCache cache,
                                ObjectMapper objectMapper) {
        this.provider = provider;
        this.promptBuilder = promptBuilder;
        this.completionParser = completionParser;
        this.validator = validator;
        this.fallbackFactory = fallbackFactory;
        this.cache = cache;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<AiGatewayResult> lookupCached(AiContext context) {
        if (!provider.isConfigured()) {
            return Optional.empty();
        }
        return cache.get(cacheKey(context))
            .map(answer -> result(answer, true, false, 0, List.of(), AiUsage.NONE));
    }

    @Override
    public AiGatewayResult answer(AiContext context, AiStreamListener listener) {
        if (!provider.isConfigured()) {
            return fallback(context, List.of(FLAG_NOT_CONFIGURED), AiUsage.NONE, 0);
        }
        List<String> flags = new ArrayList<>();
        List<String> violations = List.of();
        AiUsage usage = AiUsage.NONE;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            AiPrompt prompt = promptBuilder.build(context, violations);
            Consumer<String> sink = attempt == 1 && listener != null ? new HeadlineStreamExtractor(listener) : null;
            AiCompletion completion = provider.complete(prompt, context, sink);
            usage = usage.plus(provider.usage(completion));
            AiAnswer answer = null;
            try {
                answer = completionParser.readContent(completion.content(), AiAnswer.class);
                violations = validator.validate(answer, context);
            } catch (AiProviderException e) {
                violations = List.of("schema: " + e.getDetail());
            }
            if (violations.isEmpty()) {
                if (!context.ruleHits().isEmpty() && VERDICT_OK.equals(answer.verdict())) {
                    flags.add(FLAG_RULE_OVERRIDE);
                    return fallback(context, flags, usage, attempt);
                }
                AiAnswer normalized = normalize(answer, context);
                cache.put(cacheKey(context), normalized);
                return result(normalized, false, false, attempt, flags, usage);
            }
            log.warn("AI answer rejected template={} attempt={} violations={}", context.template(), attempt, violations);
            flags.add("attempt " + attempt + ": " + String.join("; ", violations));
        }
        return fallback(context, flags, usage, MAX_ATTEMPTS);
    }

    private AiGatewayResult fallback(AiContext context, List<String> flags, AiUsage usage, int attempts) {
        AiAnswer answer = normalize(fallbackFactory.build(context), context);
        return result(answer, false, true, attempts, flags, usage);
    }

    private AiGatewayResult result(AiAnswer answer, boolean cached, boolean fallback, int attempts, List<String> flags,
                                   AiUsage usage) {
        return new AiGatewayResult(answer, provider.providerName(), provider.modelName(), promptBuilder.promptVersion(),
            cached, fallback, attempts, List.copyOf(flags), usage);
    }

    private AiAnswer normalize(AiAnswer answer, AiContext context) {
        AiConfidence ceiling = AiConfidence.fromJson(context.confidenceCeiling()).orElse(AiConfidence.LOW);
        AiConfidence reported = AiConfidence.fromJson(answer.confidence()).orElse(AiConfidence.LOW);
        Map<String, AiAnswerMetric> metrics = new LinkedHashMap<>();
        for (AiAnswerMetric metric : answer.metrics()) {
            AiFact fact = context.fact(metric.name()).orElseThrow();
            metrics.putIfAbsent(fact.key(), new AiAnswerMetric(fact.key(), fact.value(), fact.unit(), fact.source()));
        }
        for (String required : promptBuilder.requiredMetrics(context.template())) {
            context.fact(required).ifPresent(fact -> metrics.putIfAbsent(fact.key(),
                new AiAnswerMetric(fact.key(), fact.value(), fact.unit(), fact.source())));
        }
        return answer.withConfidence(reported.atMost(ceiling).toJson()).withMetrics(List.copyOf(metrics.values()));
    }

    private String cacheKey(AiContext context) {
        try {
            String material = promptBuilder.promptVersion() + "|" + provider.providerName() + "|" + provider.modelName()
                + "|" + objectMapper.writeValueAsString(context);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Cannot build AI cache key", e);
        }
    }
}
