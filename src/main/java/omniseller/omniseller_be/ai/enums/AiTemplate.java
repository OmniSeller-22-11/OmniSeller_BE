package omniseller.omniseller_be.ai.enums;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Optional;

public enum AiTemplate {
    LISTING_CHECK, PRICE_ADVICE, ADS_ADVICE, REPORT_EXPLAIN, PROMO_CHECK, CONTENT_CHECK, GENERAL_QA;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }

    public static Optional<AiTemplate> fromJson(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
            .filter(template -> template.toJson().equalsIgnoreCase(value.strip()))
            .findFirst();
    }
}
