package omniseller.omniseller_be.ai.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.dto.gateway.AiCompletion;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.exception.AiProviderException.Reason;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.function.Consumer;

public final class StreamingCompletionReader {

    private static final String DATA_PREFIX = "data:";
    private static final String DONE = "[DONE]";

    private StreamingCompletionReader() {
    }

    public static AiCompletion read(BufferedReader reader, ObjectMapper objectMapper, Consumer<String> listener,
                                    StringBuilder raw, long startedAtNanos) throws IOException {
        StringBuilder content = new StringBuilder();
        StringBuilder refusal = new StringBuilder();
        String finishReason = null;
        int promptTokens = 0;
        int completionTokens = 0;
        int reasoningTokens = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            raw.append(line).append('\n');
            if (!line.startsWith(DATA_PREFIX)) {
                continue;
            }
            String payload = line.substring(DATA_PREFIX.length()).strip();
            if (payload.isEmpty()) {
                continue;
            }
            if (DONE.equals(payload)) {
                break;
            }
            JsonNode chunk = readChunk(objectMapper, payload);
            if (chunk.has("error")) {
                throw new AiProviderException(Reason.HTTP_ERROR, chunk.path("error").toString());
            }
            JsonNode usage = chunk.path("usage");
            if (usage.isObject()) {
                promptTokens = usage.path("prompt_tokens").asInt(0);
                completionTokens = usage.path("completion_tokens").asInt(0);
                reasoningTokens = usage.path("completion_tokens_details").path("reasoning_tokens").asInt(0);
            }
            JsonNode choice = chunk.path("choices").path(0);
            if (choice.isMissingNode()) {
                continue;
            }
            JsonNode delta = choice.path("delta");
            String piece = delta.path("content").asText("");
            if (!piece.isEmpty()) {
                content.append(piece);
                listener.accept(piece);
            }
            refusal.append(delta.path("refusal").asText(""));
            JsonNode finish = choice.path("finish_reason");
            if (finish.isTextual()) {
                finishReason = finish.asText();
            }
        }
        long latencyMs = (System.nanoTime() - startedAtNanos) / 1_000_000;
        return new AiCompletion(content.toString(), finishReason, refusal.toString(), promptTokens, completionTokens,
            reasoningTokens, latencyMs);
    }

    private static JsonNode readChunk(ObjectMapper objectMapper, String payload) {
        try {
            return objectMapper.readTree(payload);
        } catch (JsonProcessingException e) {
            throw new AiProviderException(Reason.INVALID_ENVELOPE, "stream chunk is not JSON");
        }
    }
}
