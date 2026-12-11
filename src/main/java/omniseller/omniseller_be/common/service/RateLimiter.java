package omniseller.omniseller_be.common.service;

import java.time.Duration;

public interface RateLimiter {

    RateLimitDecision tryAcquire(String bucket, int limit, Duration window);
}
