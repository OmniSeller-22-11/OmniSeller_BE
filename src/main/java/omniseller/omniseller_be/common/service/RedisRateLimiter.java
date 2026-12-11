package omniseller.omniseller_be.common.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

@Service
public class RedisRateLimiter implements RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);
    private static final String KEY_PREFIX = "rate:";
    private static final RedisScript<Long> INCREMENT = new DefaultRedisScript<>("""
        local current = redis.call('INCR', KEYS[1])
        if current == 1 then
          redis.call('EXPIRE', KEYS[1], ARGV[1])
        end
        return current
        """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final Clock clock;

    @Autowired
    public RedisRateLimiter(StringRedisTemplate redisTemplate) {
        this(redisTemplate, Clock.systemUTC());
    }

    RedisRateLimiter(StringRedisTemplate redisTemplate, Clock clock) {
        this.redisTemplate = redisTemplate;
        this.clock = clock;
    }

    @Override
    public RateLimitDecision tryAcquire(String bucket, int limit, Duration window) {
        long windowSeconds = window.toSeconds();
        long now = clock.instant().getEpochSecond();
        long windowIndex = now / windowSeconds;
        long retryAfter = (windowIndex + 1) * windowSeconds - now;
        try {
            Long count = redisTemplate.execute(INCREMENT, List.of(KEY_PREFIX + bucket + ":" + windowIndex),
                String.valueOf(windowSeconds));
            boolean allowed = count == null || count <= limit;
            return new RateLimitDecision(allowed, allowed ? 0 : retryAfter);
        } catch (DataAccessException e) {
            log.warn("Rate limiter unavailable, allowing request: {}", e.getMessage());
            return new RateLimitDecision(true, 0);
        }
    }
}
