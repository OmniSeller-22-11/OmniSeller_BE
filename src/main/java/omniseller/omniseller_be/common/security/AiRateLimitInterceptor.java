package omniseller.omniseller_be.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import omniseller.omniseller_be.common.exception.RateLimitExceededException;
import omniseller.omniseller_be.common.service.RateLimitDecision;
import omniseller.omniseller_be.common.service.RateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Duration;
import java.util.Map;

@Component
public class AiRateLimitInterceptor implements HandlerInterceptor {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final RateLimiter rateLimiter;
    private final int perUserPerMinute;
    private final int perWorkspacePerMinute;

    public AiRateLimitInterceptor(RateLimiter rateLimiter,
                                  @Value("${app.ratelimit.ai.per-user-per-minute}") int perUserPerMinute,
                                  @Value("${app.ratelimit.ai.per-workspace-per-minute}") int perWorkspacePerMinute) {
        this.rateLimiter = rateLimiter;
        this.perUserPerMinute = perUserPerMinute;
        this.perWorkspacePerMinute = perWorkspacePerMinute;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof JwtClaims claims) {
            check(rateLimiter.tryAcquire("ai:user:" + claims.userId(), perUserPerMinute, WINDOW));
        }
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (variables instanceof Map<?, ?> map && map.get("workspaceId") instanceof String workspaceId) {
            check(rateLimiter.tryAcquire("ai:workspace:" + workspaceId, perWorkspacePerMinute, WINDOW));
        }
        return true;
    }

    private static void check(RateLimitDecision decision) {
        if (!decision.allowed()) {
            throw new RateLimitExceededException(decision.retryAfterSeconds());
        }
    }
}
