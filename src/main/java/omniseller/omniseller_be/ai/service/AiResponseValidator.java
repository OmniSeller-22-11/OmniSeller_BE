package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;

import java.util.List;
import java.util.Optional;

public interface AiResponseValidator {

    List<String> validateAnalysis(ChatGptAnalysisResult result);

    Optional<String> findBannedPhrase(String text);

    List<String> bannedPhrases();
}
