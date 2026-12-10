package omniseller.omniseller_be.product.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ProductRequest(
    @NotBlank @Size(max = 255) String name,
    String description,
    String categoryPath,
    String brand,
    @NotNull @Positive Long price,
    Long originalPrice,
    Long costOfGoods,
    @NotNull @PositiveOrZero Integer stock,
    List<String> images,
    List<String> tags,
    @Positive @Max(180) Integer leadTimeDays
) {
}
