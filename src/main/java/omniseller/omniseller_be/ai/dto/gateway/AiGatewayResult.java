package omniseller.omniseller_be.ai.dto.gateway;

import omniseller.omniseller_be.ai.dto.answer.AiAnswer;

import java.util.List;

public record AiGatewayResult(
    AiAnswer answer,
    String provider,
    String model,
    String promptVersion,
    boolean cached,
    boolean fallback,
    int attempts,
    List<String> flags,
    AiUsage usage
) {
}
