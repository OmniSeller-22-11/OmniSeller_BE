package omniseller.omniseller_be.product.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.product.listing.ListingRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;

@Configuration
public class ListingRulesConfig {

    private static final String LOCATION = "product/listing-rules.json";

    @Bean
    public ListingRules listingRules(ObjectMapper objectMapper) {
        return load(objectMapper);
    }

    public static ListingRules load(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(LOCATION).getInputStream()) {
            ListingRules rules = objectMapper.readValue(input, ListingRules.class);
            if (rules.limits(rules.defaultChannel()) == null) {
                throw new IllegalStateException("Listing rules have no limits for the default channel");
            }
            return rules;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + LOCATION, e);
        }
    }
}
