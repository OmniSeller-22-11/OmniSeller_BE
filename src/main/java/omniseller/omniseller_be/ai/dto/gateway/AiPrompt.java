package omniseller.omniseller_be.ai.dto.gateway;

public record AiPrompt(
    String template,
    String promptVersion,
    String system,
    String user,
    Integer maxOutputTokens
) {
}
