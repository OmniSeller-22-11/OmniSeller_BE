package omniseller.omniseller_be.product.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductResponse(
    UUID id,
    String sku,
    String name,
    String description,
    String categoryPath,
    String brand,
    List<String> images,
    List<String> tags,
    Long price,
    Long originalPrice,
    Long costOfGoods,
    Integer stock,
    String stockStatus,
    String status,
    Instant createdAt,
    Instant updatedAt,
    Integer leadTimeDays
) {
}
