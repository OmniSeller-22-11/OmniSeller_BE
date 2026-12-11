package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.order.dto.response.ProductOrderLineResponse;
import omniseller.omniseller_be.product.dto.response.ProductChannelResponse;

import java.util.List;
import java.util.UUID;

public interface ProductInsightService {

    List<ProductChannelResponse> getChannels(UUID workspaceId, UUID productId);

    List<ProductOrderLineResponse> getRecentOrders(UUID workspaceId, UUID productId, int limit);
}
