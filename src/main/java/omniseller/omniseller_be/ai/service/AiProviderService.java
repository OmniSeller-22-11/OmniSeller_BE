package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;

public interface AiProviderService {
    ChatGptAnalysisResult analyzeContent(String selectedText, String userQuestion, String channelName, String productName);
}
