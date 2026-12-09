package omniseller.omniseller_be.ai.dto.answer;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AiAnswerReason(
    String text,
    @JsonProperty("evidence_ref") String evidenceRef
) {
}
