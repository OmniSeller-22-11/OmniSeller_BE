package omniseller.omniseller_be.workspace.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MembershipRequest(
    @NotNull UUID userId,
    @NotBlank String role
) {
}
