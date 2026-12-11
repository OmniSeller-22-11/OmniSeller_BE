package omniseller.omniseller_be.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import omniseller.omniseller_be.common.service.EntitlementService;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.UUID;

@Component
public class FeatureGateInterceptor implements HandlerInterceptor {

    private static final String WORKSPACE_VARIABLE = "workspaceId";

    private final EntitlementService entitlementService;

    public FeatureGateInterceptor(EntitlementService entitlementService) {
        this.entitlementService = entitlementService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RequiresFeature feature = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), RequiresFeature.class);
        if (feature == null) {
            feature = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequiresFeature.class);
        }
        if (feature == null) {
            return true;
        }
        UUID workspaceId = workspaceId(request);
        if (workspaceId != null) {
            entitlementService.requireFeature(workspaceId, feature.value());
        }
        return true;
    }

    private static UUID workspaceId(HttpServletRequest request) {
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (!(variables instanceof Map<?, ?> map) || !(map.get(WORKSPACE_VARIABLE) instanceof String value)) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
