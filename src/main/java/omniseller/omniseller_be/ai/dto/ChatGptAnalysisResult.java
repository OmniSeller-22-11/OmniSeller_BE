package omniseller.omniseller_be.ai.dto;

public record ChatGptAnalysisResult(
    String verdict,
    String riskLevel,
    String reason,
    String suggestion
) {}
