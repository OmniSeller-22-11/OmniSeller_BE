package omniseller.omniseller_be.ai.dto.context;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AiFinding(
    String code,
    String severity,
    String message,
    @JsonProperty("verdict_floor") String verdictFloor
) {
}
