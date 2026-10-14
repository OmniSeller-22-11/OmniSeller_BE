package omniseller.omniseller_be.shop.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ShopRequest(
    @NotNull String channel,
    @NotBlank @Size(max = 100) String shopName,
    String externalShopId
) {
}
