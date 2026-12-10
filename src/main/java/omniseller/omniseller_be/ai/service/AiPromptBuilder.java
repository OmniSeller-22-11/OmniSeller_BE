package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiPrompt;

import java.util.List;

public interface AiPromptBuilder {

    AiPrompt build(AiContext context, List<String> previousViolations);

    String promptVersion();

    List<String> requiredMetrics(String template);
}
