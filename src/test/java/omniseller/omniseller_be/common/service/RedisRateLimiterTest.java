package omniseller.omniseller_be.common.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisRateLimiterTest {

    private static final Clock CLOCK = Clock.fixed(Instant.ofEpochSecond(1_000_000_045L), ZoneOffset.UTC);

    @Mock
    private StringRedisTemplate redisTemplate;

    @Test
    void allowsUpToTheLimitInTheCurrentWindow() {
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("rate:ai:user:1:16666667")), eq("60"))).thenReturn(20L);

        RateLimitDecision decision = limiter().tryAcquire("ai:user:1", 20, Duration.ofMinutes(1));

        assertTrue(decision.allowed());
    }

    @Test
    void rejectsAboveTheLimitWithSecondsUntilTheWindowEnds() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq("60"))).thenReturn(21L);

        RateLimitDecision decision = limiter().tryAcquire("ai:user:1", 20, Duration.ofMinutes(1));

        assertFalse(decision.allowed());
        assertEquals(35, decision.retryAfterSeconds());
    }

    @Test
    void redisOutageDoesNotBlockUsers() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq("60")))
            .thenThrow(new RedisConnectionFailureException("down"));

        assertTrue(limiter().tryAcquire("ai:user:1", 20, Duration.ofMinutes(1)).allowed());
    }

    private RedisRateLimiter limiter() {
        return new RedisRateLimiter(redisTemplate, CLOCK);
    }
}
