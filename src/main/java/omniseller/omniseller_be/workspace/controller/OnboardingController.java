package omniseller.omniseller_be.workspace.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.FeatureExempt;
import omniseller.omniseller_be.workspace.dto.request.OnboardingStepRequest;
import omniseller.omniseller_be.workspace.enums.OnboardingStep;
import omniseller.omniseller_be.workspace.service.OnboardingService;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@FeatureExempt("First-run setup progress must work on every plan, including Free and expired")
@RequestMapping("/api/workspaces/{workspaceId}/onboarding")
public class OnboardingController {

    private final OnboardingService onboardingService;

    public OnboardingController(OnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @PatchMapping
    public ApiResponse<String> advance(@PathVariable UUID workspaceId, @Valid @RequestBody OnboardingStepRequest request) {
        return ApiResponse.ok(onboardingService.advance(workspaceId,
            OnboardingStep.fromJson(request.step()).orElseThrow()).toJson());
    }
}
