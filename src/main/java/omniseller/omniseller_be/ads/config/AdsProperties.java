package omniseller.omniseller_be.ads.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.ads")
public record AdsProperties(
    String zone,
    int shortWindowDays,
    int longWindowDays,
    int projectionDays,
    int staleAfterDays,
    int budgetStepPct,
    long budgetRounding,
    BigDecimal defaultTargetMarginPct
) {
}
