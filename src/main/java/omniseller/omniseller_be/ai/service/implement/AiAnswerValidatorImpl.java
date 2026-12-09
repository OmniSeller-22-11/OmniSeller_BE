package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.config.AiGuardrails;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerMetric;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerPatch;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerReason;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerSuggestion;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.dto.context.AiRuleHit;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.service.AiAnswerValidator;
import omniseller.omniseller_be.ai.support.NumberGrounding;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class AiAnswerValidatorImpl implements AiAnswerValidator {

    private static final Set<String> VERDICTS = Set.of("ok", "needs_improvement", "risky");
    private static final Set<String> BUILT_IN_REFS = Set.of("selected_text", "question");
    private static final String VND = "VND";
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal EPSILON = new BigDecimal("0.000001");
    private static final int MAX_VIOLATIONS = 10;

    private final AiGuardrails guardrails;

    public AiAnswerValidatorImpl(AiGuardrails guardrails) {
        this.guardrails = guardrails;
    }

    @Override
    public List<String> validate(AiAnswer answer, AiContext context) {
        Set<String> violations = new LinkedHashSet<>();
        if (answer == null) {
            return List.of("answer is empty");
        }
        checkVerdict(answer, violations);
        checkHeadline(answer, violations);
        checkReasons(answer, context, violations);
        checkMetrics(answer, context, violations);
        checkSuggestions(answer, context, violations);
        if (AiConfidence.fromJson(answer.confidence()).isEmpty()) {
            violations.add("confidence outside contract: " + answer.confidence());
        }
        checkRuleRefs(answer, context, violations);
        checkFollowUps(answer, violations);
        if (violations.isEmpty()) {
            checkPromises(answer, violations);
            checkNumbers(answer, context, violations);
        }
        return violations.stream().limit(MAX_VIOLATIONS).toList();
    }

    private void checkVerdict(AiAnswer answer, Set<String> violations) {
        if (answer.verdict() == null || !VERDICTS.contains(answer.verdict())) {
            violations.add("verdict outside contract: " + answer.verdict());
        }
    }

    private void checkHeadline(AiAnswer answer, Set<String> violations) {
        if (isBlank(answer.headline())) {
            violations.add("headline is empty");
        } else if (answer.headline().length() > guardrails.headlineMaxLength()) {
            violations.add("headline is longer than " + guardrails.headlineMaxLength() + " characters");
        }
    }

    private void checkReasons(AiAnswer answer, AiContext context, Set<String> violations) {
        if (answer.reasons() == null || answer.reasons().isEmpty()) {
            violations.add("reasons must contain at least one item");
            return;
        }
        if (answer.reasons().size() > guardrails.maxReasons()) {
            violations.add("reasons has more than " + guardrails.maxReasons() + " items");
        }
        Set<String> references = allowedReferences(context);
        for (AiAnswerReason reason : answer.reasons()) {
            if (reason == null || isBlank(reason.text())) {
                violations.add("reason text is empty");
            } else if (reason.evidenceRef() != null && !references.contains(reason.evidenceRef())) {
                violations.add("unknown evidence_ref: " + reason.evidenceRef());
            }
        }
    }

    private void checkMetrics(AiAnswer answer, AiContext context, Set<String> violations) {
        if (answer.metrics() == null) {
            violations.add("metrics must be an array");
            return;
        }
        for (AiAnswerMetric metric : answer.metrics()) {
            if (metric == null || metric.name() == null) {
                violations.add("metric without name");
                continue;
            }
            Optional<AiFact> fact = context.fact(metric.name());
            if (fact.isEmpty()) {
                violations.add("metric not in facts: " + metric.name());
            } else if (metric.value() == null || !matches(metric.value(), fact.get().value())) {
                violations.add("metric value differs from facts: " + metric.name());
            }
        }
    }

    private void checkSuggestions(AiAnswer answer, AiContext context, Set<String> violations) {
        if (answer.suggestions() == null) {
            violations.add("suggestions must be an array");
            return;
        }
        if (answer.suggestions().size() > guardrails.maxSuggestions()) {
            violations.add("suggestions has more than " + guardrails.maxSuggestions() + " items");
        }
        Set<BigDecimal> moneyFacts = new HashSet<>();
        context.facts().stream()
            .filter(fact -> VND.equals(fact.unit()))
            .forEach(fact -> moneyFacts.add(fact.value().abs().stripTrailingZeros()));
        for (AiAnswerSuggestion suggestion : answer.suggestions()) {
            if (suggestion == null || isBlank(suggestion.title()) || isBlank(suggestion.rationale())) {
                violations.add("suggestion needs a title and a rationale");
                continue;
            }
            if (suggestion.patch() == null) {
                violations.add("patch must be an array");
            } else {
                suggestion.patch().forEach(patch -> checkPatch(patch, context, violations));
            }
            if (suggestion.impactVnd() != null
                && !moneyFacts.contains(BigDecimal.valueOf(suggestion.impactVnd()).abs().stripTrailingZeros())) {
                violations.add("impact_vnd not in facts: " + suggestion.impactVnd());
            }
        }
    }

    private void checkPatch(AiAnswerPatch patch, AiContext context, Set<String> violations) {
        if (patch == null || patch.field() == null || !context.patchFields().contains(patch.field())) {
            violations.add("patch field not allowed: " + (patch == null ? null : patch.field()));
            return;
        }
        if (isBlank(patch.to())) {
            violations.add("patch.to is empty for " + patch.field());
            return;
        }
        guardrails.findBannedPhrases(patch.to())
            .forEach(banned -> violations.add("rewrite contains banned phrase: " + banned.phrase()));
    }

    private void checkRuleRefs(AiAnswer answer, AiContext context, Set<String> violations) {
        if (answer.ruleRefs() == null) {
            violations.add("rule_refs must be an array");
            return;
        }
        Set<String> codes = new HashSet<>();
        context.ruleHits().forEach(hit -> codes.add(hit.code()));
        answer.ruleRefs().stream()
            .filter(code -> !codes.contains(code))
            .forEach(code -> violations.add("unknown rule_ref: " + code));
    }

    private void checkFollowUps(AiAnswer answer, Set<String> violations) {
        if (answer.followUps() == null) {
            violations.add("follow_ups must be an array");
            return;
        }
        if (answer.followUps().size() > guardrails.maxFollowUps()) {
            violations.add("follow_ups has more than " + guardrails.maxFollowUps() + " items");
        }
        for (String followUp : answer.followUps()) {
            if (isBlank(followUp) || followUp.length() > guardrails.followUpMaxLength()) {
                violations.add("follow_up must be a short question");
            }
        }
    }

    private void checkPromises(AiAnswer answer, Set<String> violations) {
        for (String text : narrative(answer)) {
            guardrails.findPromise(text).ifPresent(phrase -> violations.add("promises an outcome: " + phrase));
        }
    }

    private void checkNumbers(AiAnswer answer, AiContext context, Set<String> violations) {
        List<BigDecimal> allowed = allowedNumbers(context);
        List<String> texts = new ArrayList<>(narrative(answer));
        texts.addAll(answer.followUps());
        for (String text : texts) {
            NumberGrounding.ungrounded(text, allowed, guardrails.smallIntegerLimit())
                .forEach(token -> violations.add("number not backed by facts: " + token));
        }
    }

    private List<String> narrative(AiAnswer answer) {
        List<String> texts = new ArrayList<>();
        texts.add(answer.headline());
        answer.reasons().forEach(reason -> texts.add(reason.text()));
        for (AiAnswerSuggestion suggestion : answer.suggestions()) {
            texts.add(suggestion.title());
            texts.add(suggestion.rationale());
            suggestion.patch().forEach(patch -> texts.add(patch.to()));
        }
        return texts;
    }

    private static List<BigDecimal> allowedNumbers(AiContext context) {
        List<BigDecimal> allowed = new ArrayList<>();
        context.facts().forEach(fact -> allowed.add(fact.value().abs()));
        allowed.addAll(NumberGrounding.values(context.selectedText()));
        allowed.addAll(NumberGrounding.values(context.question()));
        allowed.addAll(NumberGrounding.values(context.contextLabel()));
        for (Map<String, Object> object : context.objects().values()) {
            for (Object value : object.values()) {
                if (value instanceof String text) {
                    allowed.addAll(NumberGrounding.values(text));
                }
            }
        }
        return allowed;
    }

    private static Set<String> allowedReferences(AiContext context) {
        Set<String> references = new HashSet<>(BUILT_IN_REFS);
        context.facts().forEach(fact -> references.add(fact.key()));
        context.ruleHits().stream().map(AiRuleHit::code).forEach(references::add);
        references.addAll(context.objects().keySet());
        return references;
    }

    private static boolean matches(BigDecimal reported, BigDecimal fact) {
        int scale = Math.max(0, reported.stripTrailingZeros().scale());
        BigDecimal tolerance = HALF.multiply(BigDecimal.ONE.movePointLeft(scale)).add(EPSILON);
        return reported.subtract(fact).abs().compareTo(tolerance) <= 0;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
