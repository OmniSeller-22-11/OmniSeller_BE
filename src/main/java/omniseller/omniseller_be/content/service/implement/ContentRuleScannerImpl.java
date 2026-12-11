package omniseller.omniseller_be.content.service.implement;

import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.common.dto.ContentRulePackInfo;
import omniseller.omniseller_be.common.service.ContentRuleScanner;
import omniseller.omniseller_be.content.rules.ContentRulePack;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ContentRuleScannerImpl implements ContentRuleScanner {

    private static final String LAW_SCOPE = "law_vn";
    private static final String DEFAULT_CHANNEL = "shopee";
    private static final Set<String> CHANNEL_SCOPES = Set.of("shopee", "tiktok_shop");
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private final ContentRulePack pack;
    private final List<CompiledRule> rules;

    public ContentRuleScannerImpl(ContentRulePack pack) {
        this.pack = pack;
        this.rules = pack.rules().stream()
            .map(rule -> new CompiledRule(rule, rule.patterns().stream()
                .map(pattern -> new CompiledPattern(Pattern.compile(pattern.regex(), FLAGS), pattern.replacement()))
                .toList()))
            .toList();
    }

    @Override
    public List<ContentRuleHit> scan(String text, String channel) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC);
        String scope = scopeOf(channel);
        List<ContentRuleHit> hits = new ArrayList<>();
        for (CompiledRule compiled : rules) {
            ContentRulePack.Rule rule = compiled.rule();
            if (!inScope(rule, scope)) {
                continue;
            }
            for (CompiledPattern pattern : compiled.patterns()) {
                Matcher matcher = pattern.pattern().matcher(normalized);
                while (matcher.find()) {
                    int start = matcher.start();
                    int end = matcher.end();
                    if (hits.stream().anyMatch(hit -> start < hit.end() && end > hit.start())) {
                        continue;
                    }
                    String replacement = pattern.replacement() == null ? null
                        : pattern.pattern().matcher(matcher.group()).replaceFirst(pattern.replacement());
                    hits.add(new ContentRuleHit(rule.code(), matcher.group(), start, end, rule.severity(), rule.scope(),
                        rule.label(), rule.source(), rule.sourceUrl(), rule.reason(),
                        replacement == null ? null : replacement.strip()));
                }
            }
        }
        hits.sort(Comparator.comparingInt(ContentRuleHit::start));
        return List.copyOf(hits);
    }

    @Override
    public String rewrite(String text, List<ContentRuleHit> hits) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC);
        StringBuilder result = new StringBuilder();
        int cursor = 0;
        for (ContentRuleHit hit : hits.stream().sorted(Comparator.comparingInt(ContentRuleHit::start)).toList()) {
            if (hit.start() < cursor || hit.replacement() == null) {
                continue;
            }
            result.append(normalized, cursor, hit.start()).append(hit.replacement());
            cursor = hit.end();
        }
        result.append(normalized.substring(cursor));
        return result.toString().replaceAll("[ \\t]{2,}", " ").replaceAll(" +([,.;:!?])", "$1").strip();
    }

    @Override
    public ContentRulePackInfo info() {
        return new ContentRulePackInfo(pack.version(), pack.effectiveFrom(), pack.reviewNote(),
            pack.rules().stream().map(ContentRulePack.Rule::label).distinct().toList(),
            pack.rules().stream().map(ContentRuleScannerImpl::summary).toList());
    }

    @Override
    public List<ContentRulePackInfo.Rule> catalog(String channel) {
        String scope = scopeOf(channel);
        return pack.rules().stream().filter(rule -> inScope(rule, scope)).map(ContentRuleScannerImpl::summary).toList();
    }

    private static ContentRulePackInfo.Rule summary(ContentRulePack.Rule rule) {
        return new ContentRulePackInfo.Rule(rule.code(), rule.scope(), rule.severity(), rule.label(), rule.source());
    }

    private static String scopeOf(String channel) {
        return channel != null && CHANNEL_SCOPES.contains(channel) ? channel : DEFAULT_CHANNEL;
    }

    private static boolean inScope(ContentRulePack.Rule rule, String scope) {
        return LAW_SCOPE.equals(rule.scope()) || scope.equals(rule.scope());
    }

    private record CompiledRule(ContentRulePack.Rule rule, List<CompiledPattern> patterns) {
    }

    private record CompiledPattern(Pattern pattern, String replacement) {
    }
}
