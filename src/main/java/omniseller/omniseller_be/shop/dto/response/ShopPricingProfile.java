package omniseller.omniseller_be.shop.dto.response;

import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;

import java.util.UUID;

public record ShopPricingProfile(
    UUID shopId,
    Channel channel,
    ShopType shopType,
    BusinessEntity businessEntity
) {
}
