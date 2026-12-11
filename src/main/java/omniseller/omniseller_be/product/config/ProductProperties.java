package omniseller.omniseller_be.product.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.product")
public record ProductProperties(
    int profitListMax,
    BigDecimal targetMarginPct,
    int listingScanMax,
    int listingPassScore
) {
}
