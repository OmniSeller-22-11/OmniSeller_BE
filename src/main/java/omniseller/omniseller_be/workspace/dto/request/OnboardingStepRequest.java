package omniseller.omniseller_be.workspace.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OnboardingStepRequest(
    @NotBlank @Pattern(regexp = "connect|health|done") String step
) {
}
