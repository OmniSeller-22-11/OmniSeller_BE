package omniseller.omniseller_be.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.ai.budget")
public record AiBudgetProperties(
    boolean alertEnabled,
    BigDecimal dailyUsd,
    BigDecimal monthlyUsd,
    BigDecimal warnRatio,
    String zone,
    int topWorkspaces,
    String frontendUrl
) {
}
