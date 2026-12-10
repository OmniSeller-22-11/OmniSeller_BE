package omniseller.omniseller_be.promotion.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.promotion")
public record PromotionProperties(
    int maxSkus,
    int maxDays,
    int deepDiscountPct,
    int highMinOrderMultiple,
    long rounding,
    BigDecimal defaultTargetMarginPct
) {
}
