package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.answer.AiAnswer;

import java.util.Optional;

public interface AiAnswerCache {

    Optional<AiAnswer> get(String key);

    void put(String key, AiAnswer answer);
}
