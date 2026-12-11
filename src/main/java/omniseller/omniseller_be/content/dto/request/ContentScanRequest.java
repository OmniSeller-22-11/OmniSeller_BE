package omniseller.omniseller_be.content.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ContentScanRequest(
    @NotBlank @Size(max = 20000) String text,
    @Size(max = 20) String channel
) {
}
