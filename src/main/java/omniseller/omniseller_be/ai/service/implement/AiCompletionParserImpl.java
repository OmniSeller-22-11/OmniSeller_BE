package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.dto.gateway.AiCompletion;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.exception.AiProviderException.Reason;
import omniseller.omniseller_be.ai.service.AiCompletionParser;
import org.springframework.stereotype.Service;

@Service
public class AiCompletionParserImpl implements AiCompletionParser {

    private static final String FINISH_STOP = "stop";
    private static final String FINISH_LENGTH = "length";

    private final ObjectMapper objectMapper;

    public AiCompletionParserImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public AiCompletion readEnvelope(String responseBody, long latencyMs) {
        JsonNode envelope = readTree(responseBody);
        JsonNode choice = envelope.path("choices").path(0);
        if (choice.isMissingNode()) {
            throw new AiProviderException(Reason.INVALID_ENVELOPE, "response has no choices");
        }
        JsonNode message = choice.path("message");
        JsonNode usage = envelope.path("usage");
        return new AiCompletion(
            message.path("content").asText(""),
            choice.path("finish_reason").isTextual() ? choice.path("finish_reason").asText() : null,
            message.path("refusal").asText(""),
            usage.path("prompt_tokens").asInt(0),
            usage.path("completion_tokens").asInt(0),
            usage.path("completion_tokens_details").path("reasoning_tokens").asInt(0),
            latencyMs);
    }

    @Override
    public void requireUsable(AiCompletion completion) {
        String finishReason = completion.finishReason();
        if (FINISH_LENGTH.equals(finishReason)) {
            throw new AiProviderException(Reason.TRUNCATED,
                "finish_reason=length, raise max-output-tokens or shorten the output");
        }
        if (!FINISH_STOP.equals(finishReason)) {
            throw new AiProviderException(Reason.UNEXPECTED_FINISH, "finish_reason=" + finishReason);
        }
        if (completion.refusal() != null && !completion.refusal().isBlank()) {
            throw new AiProviderException(Reason.REFUSED, completion.refusal());
        }
        if (completion.content() == null || completion.content().isBlank()) {
            throw new AiProviderException(Reason.EMPTY_CONTENT, "message content is empty");
        }
    }

    @Override
    public <T> T readContent(String content, Class<T> resultType) {
        try {
            return objectMapper.readerFor(resultType)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .readValue(content);
        } catch (JsonProcessingException e) {
            throw new AiProviderException(Reason.CONTRACT_MISMATCH, e.getOriginalMessage());
        }
    }

    private JsonNode readTree(String responseBody) {
        try {
            return objectMapper.readTree(responseBody == null ? "" : responseBody);
        } catch (JsonProcessingException e) {
            throw new AiProviderException(Reason.INVALID_ENVELOPE, "response is not JSON");
        }
    }
}
