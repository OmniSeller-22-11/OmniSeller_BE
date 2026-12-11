package omniseller.omniseller_be.billing.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.billing")
public record BillingProperties(
    String zone,
    String freePlanCode,
    String trialPlanCode,
    int trialDays,
    int graceDays,
    int yearlyMonths,
    long minChargeAmount,
    int paymentLinkTtlMinutes,
    int staleOrderGraceMinutes,
    String frontendUrl,
    String returnPath,
    List<String> allowedCycles,
    Payos payos
) {

    public record Payos(
        String baseUrl,
        String clientId,
        String apiKey,
        String checksumKey,
        String descriptionPrefix,
        int descriptionMaxLength,
        int timeoutSeconds
    ) {

        public boolean configured() {
            return notBlank(clientId) && notBlank(apiKey) && notBlank(checksumKey);
        }

        private static boolean notBlank(String value) {
            return value != null && !value.isBlank();
        }
    }
}
