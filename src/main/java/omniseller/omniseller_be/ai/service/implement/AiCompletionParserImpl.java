package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    public <T> T parseCompletion(String responseBody, Class<T> resultType) {
        JsonNode choice = readEnvelope(responseBody).path("choices").path(0);
        if (choice.isMissingNode()) {
            throw new AiProviderException(Reason.INVALID_ENVELOPE, "response has no choices");
        }

        String finishReason = choice.path("finish_reason").asText("");
        if (FINISH_LENGTH.equals(finishReason)) {
            throw new AiProviderException(Reason.TRUNCATED, "finish_reason=length, raise max-output-tokens or shorten the output");
        }
        if (!FINISH_STOP.equals(finishReason)) {
            throw new AiProviderException(Reason.UNEXPECTED_FINISH, "finish_reason=" + finishReason);
        }

        JsonNode message = choice.path("message");
        String refusal = message.path("refusal").asText("");
        if (!refusal.isBlank()) {
            throw new AiProviderException(Reason.REFUSED, refusal);
        }

        String content = message.path("content").asText("");
        if (content.isBlank()) {
            throw new AiProviderException(Reason.EMPTY_CONTENT, "message content is empty");
        }
        return readContent(content, resultType);
    }

    private JsonNode readEnvelope(String responseBody) {
        try {
            return objectMapper.readTree(responseBody == null ? "" : responseBody);
        } catch (JsonProcessingException e) {
            throw new AiProviderException(Reason.INVALID_ENVELOPE, "response is not JSON");
        }
    }

    private <T> T readContent(String content, Class<T> resultType) {
        try {
            return objectMapper.readValue(content, resultType);
        } catch (JsonProcessingException e) {
            throw new AiProviderException(Reason.CONTRACT_MISMATCH, e.getOriginalMessage());
        }
    }
}
