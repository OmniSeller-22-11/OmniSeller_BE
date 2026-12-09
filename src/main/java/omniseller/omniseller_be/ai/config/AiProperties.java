package omniseller.omniseller_be.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
    String provider,
    ProviderSettings ollama,
    ProviderSettings openai,
    Recording recording
) {

    public record ProviderSettings(
        String baseUrl,
        String apiKey,
        String model,
        String reasoningEffort,
        Double temperature,
        String tokenLimitParam,
        int maxOutputTokens,
        int timeoutSeconds
    ) {
    }

    public record Recording(
        boolean enabled,
        String directory
    ) {
    }
}
