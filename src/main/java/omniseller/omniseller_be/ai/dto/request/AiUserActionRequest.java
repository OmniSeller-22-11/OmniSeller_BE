package omniseller.omniseller_be.ai.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiUserActionRequest(
    @NotBlank @Pattern(regexp = "(?i)applied|copied|dismissed") String action,
    @Size(max = 200) String reason
) {
}
