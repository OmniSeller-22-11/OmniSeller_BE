package omniseller.omniseller_be.shop.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;

@Configuration
@EnableConfigurationProperties(SyncProperties.class)
public class SyncConfig {

    private static final String FAILURE_EMAIL = "sync/failure-email.json";

    @Bean
    public SyncFailureEmailTemplate syncFailureEmailTemplate(ObjectMapper objectMapper) {
        return loadFailureEmail(objectMapper);
    }

    public static SyncFailureEmailTemplate loadFailureEmail(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(FAILURE_EMAIL).getInputStream()) {
            return objectMapper.readValue(input, SyncFailureEmailTemplate.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + FAILURE_EMAIL, e);
        }
    }
}
