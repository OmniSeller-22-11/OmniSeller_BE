package omniseller.omniseller_be.workspace.service;

import omniseller.omniseller_be.workspace.enums.OnboardingStep;

import java.util.UUID;

public interface OnboardingService {

    OnboardingStep advance(UUID workspaceId, OnboardingStep step);
}
