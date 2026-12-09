package omniseller.omniseller_be.shop.service;

import omniseller.omniseller_be.shop.dto.request.ShopRequest;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.dto.response.SyncJobResponse;

import java.util.List;
import java.util.UUID;

public interface ShopService {

    List<ShopResponse> getShops(UUID workspaceId);

    ShopResponse connectShop(UUID workspaceId, ShopRequest request);

    void disconnectShop(UUID workspaceId, UUID shopId);

    SyncJobResponse triggerSync(UUID workspaceId, UUID shopId);

    ShopResponse reconnectShop(UUID workspaceId, UUID shopId);

    ShopPricingProfile getPricingProfile(UUID workspaceId, UUID shopId);
}
