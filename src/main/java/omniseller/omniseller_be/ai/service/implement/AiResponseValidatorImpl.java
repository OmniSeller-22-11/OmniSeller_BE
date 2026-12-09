package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import omniseller.omniseller_be.ai.service.AiResponseValidator;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class AiResponseValidatorImpl implements AiResponseValidator {

    private static final String VERDICT_OK = "ok";
    private static final Set<String> VERDICTS = Set.of("ok", "needs_improvement", "risky");
    private static final Set<String> RISK_LEVELS = Set.of("low", "medium", "high");
    private static final List<String> BANNED_PHRASES = List.of(
        "chính hãng 100%", "giá rẻ nhất", "tốt nhất thị trường",
        "chữa bệnh", "trị dứt điểm", "cam kết hiệu quả",
        "vĩnh viễn không đối thủ", "đỉnh cao", "triệt để"
    );

    @Override
    public List<String> validateAnalysis(ChatGptAnalysisResult result) {
        List<String> violations = new ArrayList<>();
        if (result.verdict() == null || !VERDICTS.contains(result.verdict())) {
            violations.add("verdict outside contract: " + result.verdict());
        }
        if (result.riskLevel() == null || !RISK_LEVELS.contains(result.riskLevel())) {
            violations.add("riskLevel outside contract: " + result.riskLevel());
        }
        if (isBlank(result.reason())) {
            violations.add("reason is empty");
        }
        if (!VERDICT_OK.equals(result.verdict()) && isBlank(result.suggestion())) {
            violations.add("suggestion is required when verdict is not ok");
        }
        findBannedPhrase(result.suggestion())
            .ifPresent(phrase -> violations.add("suggestion contains banned phrase: " + phrase));
        return violations;
    }

    @Override
    public Optional<String> findBannedPhrase(String text) {
        if (isBlank(text)) {
            return Optional.empty();
        }
        String normalized = normalize(text);
        return BANNED_PHRASES.stream()
            .filter(phrase -> normalized.contains(normalize(phrase)))
            .findFirst();
    }

    @Override
    public List<String> bannedPhrases() {
        return BANNED_PHRASES;
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
