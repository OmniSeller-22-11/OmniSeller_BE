package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.gateway.AiCompletion;

public interface AiCompletionParser {

    AiCompletion readEnvelope(String responseBody, long latencyMs);

    void requireUsable(AiCompletion completion);

    <T> T readContent(String content, Class<T> resultType);
}
