package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.config.AiGuardrails;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerMetric;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerPatch;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerReason;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerSuggestion;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.dto.context.AiFinding;
import omniseller.omniseller_be.ai.dto.context.AiRuleHit;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.service.AiAnswerValidator;
import omniseller.omniseller_be.ai.support.NumberGrounding;
import omniseller.omniseller_be.common.service.ContentRuleScanner;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AiAnswerValidatorImpl implements AiAnswerValidator {

    private static final Set<String> VERDICTS = Set.of("ok", "needs_improvement", "risky");
    private static final Set<String> BUILT_IN_REFS = Set.of("selected_text", "question");
    private static final String VND = "VND";
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal EPSILON = new BigDecimal("0.000001");
    private static final int MAX_VIOLATIONS = 10;
    private static final List<String> VERDICT_ORDER = List.of("ok", "needs_improvement", "risky");
    private static final String RATIO = "ratio";
    private static final String INFO = "info";
    private static final String MONEY = "money";
    private static final String ANY = "any";
    private static final String CONTENT_TEMPLATE = "content_check";
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"|“([^”]+)”");

    private final AiGuardrails guardrails;
    private final ContentRuleScanner contentRuleScanner;

    public AiAnswerValidatorImpl(AiGuardrails guardrails, ContentRuleScanner contentRuleScanner) {
        this.guardrails = guardrails;
        this.contentRuleScanner = contentRuleScanner;
    }

    @Override
    public List<String> validate(AiAnswer answer, AiContext context) {
        Set<String> violations = new LinkedHashSet<>();
        if (answer == null) {
            return List.of("answer is empty");
        }
        checkVerdict(answer, violations);
        checkFindings(answer, context, violations);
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
            checkPromises(answer, context, violations);
            checkNumbers(answer, context, violations);
        }
        return violations.stream().limit(MAX_VIOLATIONS).toList();
    }

    private void checkVerdict(AiAnswer answer, Set<String> violations) {
        if (answer.verdict() == null || !VERDICTS.contains(answer.verdict())) {
            violations.add("verdict outside contract: " + answer.verdict());
        }
    }

    private void checkFindings(AiAnswer answer, AiContext context, Set<String> violations) {
        int reported = verdictRank(answer.verdict());
        if (reported < 0) {
            return;
        }
        for (AiFinding finding : context.findings()) {
            int floor = verdictRank(finding.verdictFloor());
            if (floor > reported) {
                violations.add("verdict " + answer.verdict() + " is lighter than finding " + finding.code());
            }
        }
    }

    static int verdictRank(String verdict) {
        return verdict == null ? -1 : VERDICT_ORDER.indexOf(verdict);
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
                checkComputedPatches(suggestion, context, violations);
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
        contentRuleScanner.scan(patch.to(), null).stream()
            .filter(hit -> !INFO.equals(hit.severity()))
            .forEach(hit -> violations.add("rewrite contains banned phrase: " + hit.matched()));
        AiGuardrails.LengthPatch length = guardrails.lengthPatches().get(patch.field());
        if (length != null) {
            int size = patch.to().strip().length();
            boolean tooShort = context.fact(length.minFact()).filter(fact -> size < fact.value().intValue()).isPresent();
            boolean tooLong = context.fact(length.maxFact()).filter(fact -> size > fact.value().intValue()).isPresent();
            if (tooShort || tooLong) {
                violations.add(length.violation());
            }
        }
    }

    private void checkComputedPatches(AiAnswerSuggestion suggestion, AiContext context, Set<String> violations) {
        for (AiAnswerPatch patch : suggestion.patch()) {
            if (patch == null || patch.field() == null || isBlank(patch.to())) {
                continue;
            }
            AiGuardrails.ComputedPatch rule = guardrails.computedPatches().get(patch.field());
            if (rule == null) {
                continue;
            }
            List<BigDecimal> proposed = ANY.equals(rule.number())
                ? candidates(parseNumber(patch.to(), RATIO), parseNumber(patch.to(), MONEY))
                : candidates(parseNumber(patch.to(), rule.number()));
            boolean computed = context.facts().stream()
                .filter(fact -> rule.facts().contains(fact.key()))
                .anyMatch(fact -> proposed.stream().anyMatch(value -> fact.value().compareTo(value) == 0));
            if (!computed) {
                violations.add(rule.computedViolation());
            }
            if (rule.mention() != null && !suggestion.rationale().contains(rule.mention())
                && !suggestion.title().contains(rule.mention())) {
                violations.add(rule.mentionViolation());
            }
        }
    }

    private static List<BigDecimal> candidates(BigDecimal... values) {
        return Arrays.stream(values).filter(Objects::nonNull).toList();
    }

    private static BigDecimal parseNumber(String value, String kind) {
        if (RATIO.equals(kind)) {
            String compact = value.strip().replace(" ", "");
            String normalized = compact.contains(".") ? compact.replace(",", "") : compact.replace(',', '.');
            try {
                return new BigDecimal(normalized.replaceAll("[^0-9.]", ""));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        String digits = value.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? null : new BigDecimal(digits);
    }

    private void checkRuleRefs(AiAnswer answer, AiContext context, Set<String> violations) {
        if (answer.ruleRefs() == null) {
            violations.add("rule_refs must be an array");
            return;
        }
        Set<String> codes = new HashSet<>();
        context.ruleHits().forEach(hit -> codes.add(hit.code()));
        if (CONTENT_TEMPLATE.equals(context.template())) {
            contentRuleScanner.info().rules().forEach(rule -> codes.add(rule.code()));
        }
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

    private void checkPromises(AiAnswer answer, AiContext context, Set<String> violations) {
        String selected = context.selectedText() == null ? "" : context.selectedText().toLowerCase(Locale.ROOT);
        for (String text : narrative(answer)) {
            guardrails.findPromise(withoutQuotedSelection(text, selected))
                .ifPresent(phrase -> violations.add("promises an outcome: " + phrase));
        }
    }

    private static String withoutQuotedSelection(String text, String selected) {
        if (text == null) {
            return null;
        }
        Matcher matcher = QUOTED.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String quoted = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            matcher.appendReplacement(result, selected.contains(quoted.toLowerCase(Locale.ROOT)) ? ""
                : Matcher.quoteReplacement(matcher.group()));
        }
        matcher.appendTail(result);
        return result.toString();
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
        context.ruleHits().forEach(hit -> {
            allowed.addAll(NumberGrounding.values(hit.phrase()));
            allowed.addAll(NumberGrounding.values(hit.source()));
        });
        context.objects().values().forEach(object -> collectNumbers(object, allowed));
        return allowed;
    }

    private static void collectNumbers(Object value, List<BigDecimal> allowed) {
        switch (value) {
            case String text -> allowed.addAll(NumberGrounding.values(text));
            case Map<?, ?> map -> map.values().forEach(item -> collectNumbers(item, allowed));
            case Iterable<?> items -> items.forEach(item -> collectNumbers(item, allowed));
            case null, default -> {
            }
        }
    }

    private static Set<String> allowedReferences(AiContext context) {
        Set<String> references = new HashSet<>(BUILT_IN_REFS);
        context.facts().forEach(fact -> references.add(fact.key()));
        context.ruleHits().stream().map(AiRuleHit::code).forEach(references::add);
        context.findings().stream().map(AiFinding::code).forEach(references::add);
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
