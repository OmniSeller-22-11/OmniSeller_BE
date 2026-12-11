package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.service.AiAnswerCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
public class AiAnswerCacheImpl implements AiAnswerCache {

    private static final Logger log = LoggerFactory.getLogger(AiAnswerCacheImpl.class);
    private static final String KEY_PREFIX = "ai:answer:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final AiProperties.Cache settings;

    public AiAnswerCacheImpl(StringRedisTemplate redisTemplate, ObjectMapper objectMapper, AiProperties properties) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.settings = properties.cache();
    }

    @Override
    public Optional<AiAnswer> get(String key) {
        if (!enabled()) {
            return Optional.empty();
        }
        try {
            String value = redisTemplate.opsForValue().get(KEY_PREFIX + key);
            return value == null ? Optional.empty() : Optional.of(objectMapper.readValue(value, AiAnswer.class));
        } catch (DataAccessException | JsonProcessingException e) {
            log.warn("AI answer cache read skipped: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, AiAnswer answer) {
        if (!enabled()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + key, objectMapper.writeValueAsString(answer),
                Duration.ofHours(settings.ttlHours()));
        } catch (DataAccessException | JsonProcessingException e) {
            log.warn("AI answer cache write skipped: {}", e.getMessage());
        }
    }

    private boolean enabled() {
        return settings != null && settings.enabled() && settings.ttlHours() > 0;
    }
}
