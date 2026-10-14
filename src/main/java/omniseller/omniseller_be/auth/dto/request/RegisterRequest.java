package omniseller.omniseller_be.auth.dto.request;

import jakarta.validation.constraints.*;

public record RegisterRequest(
    @Email @NotBlank String email,
    @NotBlank @Size(min = 8) String password,
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Size(max = 100) String workspaceName
) {}
