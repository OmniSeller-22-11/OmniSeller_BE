package omniseller.omniseller_be.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.List;

@ConfigurationProperties(prefix = "app.radar")
public record RadarProperties(
    String zone,
    int salesWindowDays,
    int leadTimeDays,
    int adsConsecutiveDays,
    int adsWindowDays,
    BigDecimal defaultMarginPct,
    long minImpact,
    int maxProducts,
    int maxListingScans,
    int maxTextLength,
    int tokenWarningDays,
    List<Integer> snoozeDays,
    Confidence confidence,
    Prepare prepare
) {

    public record Prepare(
        boolean enabled,
        int maxCards,
        int maxGenerations
    ) {
    }

    public record Confidence(
        BigDecimal ads,
        BigDecimal adsShortData,
        BigDecimal missingFees,
        BigDecimal stock,
        BigDecimal lossSku,
        BigDecimal promotion,
        BigDecimal promotionNoSales,
        BigDecimal listing,
        BigDecimal reconnect,
        BigDecimal syncError,
        BigDecimal tokenExpiring
    ) {
    }
}
