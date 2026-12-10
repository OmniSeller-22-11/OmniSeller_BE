package omniseller.omniseller_be.content.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.content.rules.ContentRulePack;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;

@Configuration
public class ContentRuleConfig {

    private static final String LOCATION = "content/rule-pack.json";

    @Bean
    public ContentRulePack contentRulePack(ObjectMapper objectMapper) {
        return load(objectMapper);
    }

    public static ContentRulePack load(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(LOCATION).getInputStream()) {
            ContentRulePack pack = objectMapper.copy().findAndRegisterModules().readValue(input, ContentRulePack.class);
            if (pack.rules() == null || pack.rules().isEmpty() || pack.effectiveFrom() == null) {
                throw new IllegalStateException("Content rule pack needs rules and an effective date");
            }
            return pack;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + LOCATION, e);
        }
    }
}
