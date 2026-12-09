package omniseller.omniseller_be.ai.dto.answer;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record AiAnswerSuggestion(
    String title,
    String rationale,
    List<AiAnswerPatch> patch,
    @JsonProperty("impact_vnd") Long impactVnd
) {
}
