package omniseller.omniseller_be.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
    String provider,
    ProviderSettings ollama,
    ProviderSettings openai,
    Recording recording,
    Cache cache,
    Stream stream,
    Context context
) {

    public record ProviderSettings(
        String baseUrl,
        String apiKey,
        String model,
        String reasoningEffort,
        Double temperature,
        String tokenLimitParam,
        int maxOutputTokens,
        int timeoutSeconds,
        BigDecimal inputUsdPerMillion,
        BigDecimal outputUsdPerMillion
    ) {
    }

    public record Recording(
        boolean enabled,
        String directory
    ) {
    }

    public record Cache(
        boolean enabled,
        int ttlHours
    ) {
    }

    public record Stream(
        long timeoutMs
    ) {
    }

    public record Context(
        BigDecimal targetMarginPct,
        int orderWindowDays,
        int minDataDays,
        int minOrdersForDeliveredRate
    ) {
    }
}
