package omniseller.omniseller_be.audit.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ChangeRequestRequest(
    @NotBlank String targetType,
    @NotNull UUID targetId,
    @NotBlank String fieldChanged,
    String beforeValue,
    String afterValue
) {
}
