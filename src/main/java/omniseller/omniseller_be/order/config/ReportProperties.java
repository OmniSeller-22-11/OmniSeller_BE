package omniseller.omniseller_be.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.report")
public record ReportProperties(
    String zone,
    int defaultDays,
    int summaryDays,
    int maxDays,
    int topSkus,
    int anomalyMinDays,
    BigDecimal anomalyThreshold,
    BigDecimal anomalyMinDeviationPct,
    BigDecimal dropWarningPct,
    BigDecimal dropRiskyPct,
    BigDecimal channelConcentrationPct
) {
}
