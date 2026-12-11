package omniseller.omniseller_be.ai.dto.answer;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record AiAnswer(
    String verdict,
    String headline,
    List<AiAnswerReason> reasons,
    List<AiAnswerMetric> metrics,
    List<AiAnswerSuggestion> suggestions,
    String confidence,
    @JsonProperty("rule_refs") List<String> ruleRefs,
    @JsonProperty("follow_ups") List<String> followUps
) {

    public AiAnswer withConfidence(String value) {
        return new AiAnswer(verdict, headline, reasons, metrics, suggestions, value, ruleRefs, followUps);
    }

    public AiAnswer withMetrics(List<AiAnswerMetric> value) {
        return new AiAnswer(verdict, headline, reasons, value, suggestions, confidence, ruleRefs, followUps);
    }
}
