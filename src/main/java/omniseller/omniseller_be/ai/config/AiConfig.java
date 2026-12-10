package omniseller.omniseller_be.ai.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;

@Configuration
@EnableConfigurationProperties({AiProperties.class, RadarProperties.class})
public class AiConfig {

    private static final String GUARDRAILS_LOCATION = "ai/guardrails.json";

    @Bean
    public AiGuardrails aiGuardrails(ObjectMapper objectMapper) {
        return loadGuardrails(objectMapper);
    }

    public static AiGuardrails loadGuardrails(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(GUARDRAILS_LOCATION).getInputStream()) {
            return objectMapper.readValue(input, AiGuardrails.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load AI guardrails " + GUARDRAILS_LOCATION, e);
        }
    }
}
