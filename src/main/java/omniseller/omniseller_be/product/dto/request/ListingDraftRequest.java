package omniseller.omniseller_be.product.dto.request;

import jakarta.validation.constraints.Size;

import java.util.List;

public record ListingDraftRequest(
    @Size(max = 500) String name,
    @Size(max = 20000) String description,
    @Size(max = 500) String categoryPath,
    @Size(max = 50) List<String> tags,
    @Size(max = 50) List<String> images,
    @Size(max = 20) String channel
) {
}
