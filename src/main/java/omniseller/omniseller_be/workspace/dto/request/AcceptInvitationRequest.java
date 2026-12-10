package omniseller.omniseller_be.workspace.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AcceptInvitationRequest(
    @NotBlank @Size(max = 200) String token,
    @Size(max = 100) String name,
    @Size(max = 100) String password
) {
}
