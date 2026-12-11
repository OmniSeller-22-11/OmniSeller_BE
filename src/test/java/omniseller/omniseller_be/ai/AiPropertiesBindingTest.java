package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.ai.config.AiProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

class AiPropertiesBindingTest {

    @Test
    void defaultsTargetGpt6LunaInProductionAndQwen3Locally() throws IOException {
        AiProperties properties = bindDefaults();

        assertEquals("ollama", properties.provider());

        AiProperties.ProviderSettings openai = properties.openai();
        assertEquals("gpt-6-luna", openai.model());
        assertEquals("low", openai.reasoningEffort());
        assertNull(openai.temperature());
        assertEquals("max_completion_tokens", openai.tokenLimitParam());
        assertEquals(4000, openai.maxOutputTokens());
        assertEquals(60, openai.timeoutSeconds());

        AiProperties.ProviderSettings ollama = properties.ollama();
        assertEquals("qwen3:1.7b", ollama.model());
        assertEquals("none", ollama.reasoningEffort());
        assertEquals(0.0, ollama.temperature());
        assertEquals("max_tokens", ollama.tokenLimitParam());
        assertEquals(1200, ollama.maxOutputTokens());
        assertEquals(180, ollama.timeoutSeconds());

        assertEquals(0, new java.math.BigDecimal("0.10").compareTo(openai.inputUsdPerMillion()));
        assertEquals(0, new java.math.BigDecimal("0.50").compareTo(openai.outputUsdPerMillion()));
        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(ollama.inputUsdPerMillion()));

        assertFalse(properties.recording().enabled());
        assertTrue(properties.cache().enabled());
        assertEquals(24, properties.cache().ttlHours());
        assertEquals(30, properties.context().orderWindowDays());
        assertEquals(14, properties.context().minDataDays());
        assertEquals(0, java.math.BigDecimal.TEN.compareTo(properties.context().targetMarginPct()));
    }

    private static AiProperties bindDefaults() throws IOException {
        List<PropertySource<?>> loaded = new PropertiesPropertySourceLoader()
            .load("application", new ClassPathResource("application.properties"));
        MutablePropertySources sources = new MutablePropertySources();
        loaded.forEach(sources::addLast);
        Binder binder = new Binder(
            ConfigurationPropertySources.from(sources),
            new PropertySourcesPlaceholdersResolver(sources));
        return binder.bind("app.ai", AiProperties.class).get();
    }
}
