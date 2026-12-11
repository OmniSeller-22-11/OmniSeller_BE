package omniseller.omniseller_be.common;

import omniseller.omniseller_be.common.security.FeatureExempt;
import omniseller.omniseller_be.common.security.RequiresFeature;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FeatureGateCoverageTest {

    private static final Pattern WORKSPACE_ROUTE = Pattern.compile("^/(?:api/)?workspaces/\\{workspaceId}/([a-z-]+)");
    private static final Map<String, String> GATED = Map.ofEntries(
        Map.entry("products", "product"),
        Map.entry("cost-profiles", "pricing"),
        Map.entry("pricing", "pricing"),
        Map.entry("ad-campaigns", "ads"),
        Map.entry("promotions", "promotion"),
        Map.entry("content-checks", "content_check"),
        Map.entry("orders", "report"),
        Map.entry("shops", "workspace"),
        Map.entry("members", "workspace"),
        Map.entry("audit-log", "workspace"),
        Map.entry("ai", "ai"));
    private static final Set<String> OPEN = Set.of("subscription", "billing", "onboarding", "usage");

    @Test
    void everyWorkspaceRouteDeclaresItsFeatureOrIsExplicitlyOpen() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> problems = new ArrayList<>();
        for (var candidate : scanner.findCandidateComponents("omniseller.omniseller_be")) {
            Class<?> controller = Class.forName(candidate.getBeanClassName());
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) {
                    continue;
                }
                for (String path : fullPaths(controller, mapping)) {
                    Matcher route = WORKSPACE_ROUTE.matcher(path);
                    if (!route.find()) {
                        continue;
                    }
                    String segment = route.group(1);
                    RequiresFeature declared = declared(controller, method);
                    String expected = GATED.get(segment);
                    if (expected != null && (declared == null || !expected.equals(declared.value()))) {
                        problems.add(path + " must declare @RequiresFeature(\"" + expected + "\")");
                    }
                    if (expected == null && !OPEN.contains(segment)) {
                        problems.add(path + " is neither gated nor listed as open");
                    }
                    if (OPEN.contains(segment) && !AnnotatedElementUtils.hasAnnotation(controller, FeatureExempt.class)) {
                        problems.add(path + " is open but its controller has no @FeatureExempt reason");
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    private static List<String> fullPaths(Class<?> controller, RequestMapping mapping) {
        RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
        String[] prefixes = base == null || base.path().length == 0 ? new String[]{""} : base.path();
        String[] suffixes = mapping.path().length == 0 ? new String[]{""} : mapping.path();
        List<String> paths = new ArrayList<>();
        for (String prefix : prefixes) {
            for (String suffix : suffixes) {
                paths.add(prefix + suffix);
            }
        }
        return paths;
    }

    private static RequiresFeature declared(Class<?> controller, Method method) {
        RequiresFeature onMethod = AnnotatedElementUtils.findMergedAnnotation(method, RequiresFeature.class);
        return onMethod != null ? onMethod : AnnotatedElementUtils.findMergedAnnotation(controller, RequiresFeature.class);
    }
}
