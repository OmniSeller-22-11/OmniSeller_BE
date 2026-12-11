package omniseller.omniseller_be.ai.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;

@Configuration
@EnableConfigurationProperties({AiProperties.class, RadarProperties.class, AiBudgetProperties.class})
public class AiConfig {

    private static final String GUARDRAILS_LOCATION = "ai/guardrails.json";
    private static final String REMINDER_PROMPTS_LOCATION = "ai/reminder-prompts.json";
    private static final String BUDGET_EMAIL_LOCATION = "ai/budget-alert-email.json";

    @Bean
    public AiGuardrails aiGuardrails(ObjectMapper objectMapper) {
        return loadGuardrails(objectMapper);
    }

    @Bean
    public ReminderPrompts reminderPrompts(ObjectMapper objectMapper) {
        return loadReminderPrompts(objectMapper);
    }

    @Bean
    public AiBudgetEmailTemplate aiBudgetEmailTemplate(ObjectMapper objectMapper) {
        return loadBudgetEmail(objectMapper);
    }

    public static AiBudgetEmailTemplate loadBudgetEmail(ObjectMapper objectMapper) {
        return load(objectMapper, BUDGET_EMAIL_LOCATION, AiBudgetEmailTemplate.class);
    }

    public static AiGuardrails loadGuardrails(ObjectMapper objectMapper) {
        return load(objectMapper, GUARDRAILS_LOCATION, AiGuardrails.class);
    }

    public static ReminderPrompts loadReminderPrompts(ObjectMapper objectMapper) {
        return load(objectMapper, REMINDER_PROMPTS_LOCATION, ReminderPrompts.class);
    }

    private static <T> T load(ObjectMapper objectMapper, String location, Class<T> type) {
        try (InputStream input = new ClassPathResource(location).getInputStream()) {
            return objectMapper.readValue(input, type);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load AI resource " + location, e);
        }
    }
}
