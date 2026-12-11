package omniseller.omniseller_be.auth.dto.response;

import java.util.UUID;

public record WorkspaceInfo(UUID id, String name, String planCode, String planName, String role,
                            String onboardingStep) {}
