package omniseller.omniseller_be.common;

import omniseller.omniseller_be.common.security.FeatureExempt;
import omniseller.omniseller_be.common.security.RequiresFeature;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeatureDeclarationTest {

    private static final String BASE_PACKAGE = "omniseller.omniseller_be";
    private static final Set<String> KNOWN_FEATURES = Set.of(
        "product", "content_check", "pricing", "report", "ads", "promotion", "workspace", "ai");
    private static final Set<String> EXEMPT_CONTROLLERS = Set.of(
        "AiCostAdminController", "AuthController", "BillingController", "FeeScheduleAdminController", "OnboardingController",
        "SiteController", "UsageController");

    @Test
    void everyEndpointDeclaresAFeatureOrAnExplicitExemption() throws Exception {
        List<String> missing = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        Set<String> exempt = new TreeSet<>();
        int endpoints = 0;
        for (Class<?> controller : controllers()) {
            RequiresFeature classFeature = AnnotatedElementUtils.findMergedAnnotation(controller, RequiresFeature.class);
            boolean classExempt = AnnotatedElementUtils.hasAnnotation(controller, FeatureExempt.class);
            for (Method method : controller.getDeclaredMethods()) {
                if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                    continue;
                }
                endpoints++;
                RequiresFeature feature = AnnotatedElementUtils.findMergedAnnotation(method, RequiresFeature.class);
                feature = feature == null ? classFeature : feature;
                boolean isExempt = classExempt || AnnotatedElementUtils.hasAnnotation(method, FeatureExempt.class);
                String name = controller.getSimpleName() + "." + method.getName();
                if (feature == null && !isExempt) {
                    missing.add(name);
                } else if (feature != null && !KNOWN_FEATURES.contains(feature.value())) {
                    unknown.add(name + " -> " + feature.value());
                } else if (feature == null) {
                    exempt.add(controller.getSimpleName());
                }
            }
        }

        assertTrue(endpoints > 50, "controller scan found only " + endpoints + " endpoints");
        assertTrue(missing.isEmpty(), "endpoints without @RequiresFeature or @FeatureExempt: " + missing);
        assertTrue(unknown.isEmpty(), "endpoints with an unknown feature code: " + unknown);
        assertEquals(EXEMPT_CONTROLLERS, exempt, "only non-business controllers may be exempt");
    }

    @Test
    void exemptionsCarryAReason() throws Exception {
        for (Class<?> controller : controllers()) {
            FeatureExempt exempt = controller.getAnnotation(FeatureExempt.class);
            if (exempt != null) {
                assertFalse(exempt.value().isBlank(), controller.getSimpleName() + " exemption needs a reason");
            }
        }
    }

    private static List<Class<?>> controllers() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Class<?>> controllers = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(BASE_PACKAGE)) {
            controllers.add(Class.forName(definition.getBeanClassName()));
        }
        return controllers;
    }
}
