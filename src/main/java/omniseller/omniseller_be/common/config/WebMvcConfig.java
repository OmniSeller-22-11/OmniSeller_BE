package omniseller.omniseller_be.common.config;

import omniseller.omniseller_be.common.security.AiRateLimitInterceptor;
import omniseller.omniseller_be.common.security.CurrentUserResolver;
import omniseller.omniseller_be.common.security.FeatureGateInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private static final String AI_ROUTES = "/api/workspaces/*/ai/**";

    private final CurrentUserResolver currentUserResolver;
    private final FeatureGateInterceptor featureGateInterceptor;
    private final AiRateLimitInterceptor aiRateLimitInterceptor;

    public WebMvcConfig(CurrentUserResolver currentUserResolver,
                        FeatureGateInterceptor featureGateInterceptor,
                        AiRateLimitInterceptor aiRateLimitInterceptor) {
        this.currentUserResolver = currentUserResolver;
        this.featureGateInterceptor = featureGateInterceptor;
        this.aiRateLimitInterceptor = aiRateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(featureGateInterceptor);
        registry.addInterceptor(aiRateLimitInterceptor).addPathPatterns(AI_ROUTES);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentUserResolver);
    }
}
