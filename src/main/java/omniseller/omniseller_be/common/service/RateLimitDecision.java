package omniseller.omniseller_be.common.service;

public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {
}
