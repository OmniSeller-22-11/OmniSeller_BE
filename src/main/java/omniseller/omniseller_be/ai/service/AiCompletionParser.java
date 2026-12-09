package omniseller.omniseller_be.ai.service;

public interface AiCompletionParser {

    <T> T parseCompletion(String responseBody, Class<T> resultType);
}
