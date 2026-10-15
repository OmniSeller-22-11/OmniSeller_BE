package omniseller.omniseller_be.content.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ContentCheckRequest(
    @NotNull UUID productListingId
) {
}
