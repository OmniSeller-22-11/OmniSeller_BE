package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.gateway.AiCompletion;
import omniseller.omniseller_be.ai.dto.gateway.AiPrompt;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;

import java.util.function.Consumer;

public interface AiProviderService {

    boolean isConfigured();

    String providerName();

    String modelName();

    AiCompletion complete(AiPrompt prompt, Object recordedInput, Consumer<String> contentListener);

    AiUsage usage(AiCompletion completion);
}
