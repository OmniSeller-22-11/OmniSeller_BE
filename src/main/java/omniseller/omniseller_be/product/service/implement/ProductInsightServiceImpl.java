package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.order.dto.response.ProductOrderLineResponse;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.product.dto.response.ProductChannelResponse;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.service.ProductInsightService;
import omniseller.omniseller_be.product.service.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ProductInsightServiceImpl implements ProductInsightService {

    private static final int MAX_RECENT_ORDERS = 50;

    private final ProductService productService;
    private final ProductListingRepository listingRepository;
    private final OrderService orderService;
    private final PermissionEvaluator permissionEvaluator;

    public ProductInsightServiceImpl(ProductService productService, ProductListingRepository listingRepository,
                                     OrderService orderService,
                                     PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.productService = productService;
        this.listingRepository = listingRepository;
        this.orderService = orderService;
    }

    @Override
    public List<ProductChannelResponse> getChannels(UUID workspaceId, UUID productId) {
        productService.getProduct(workspaceId, productId);
        return permissionEvaluator.visible(listingRepository.findByProductId(productId),
                listing -> listing.getShop().getId()).stream()
            .map(listing -> new ProductChannelResponse(
                listing.getShop().getId(),
                listing.getShop().getShopName(),
                listing.getShop().getChannel().toJson(),
                listing.getExternalSku(),
                listing.getExternalItemId(),
                listing.getChannelPrice(),
                listing.getChannelStock(),
                listing.getChannelStatus() == null ? null : listing.getChannelStatus().toJson()))
            .sorted(Comparator.comparing(ProductChannelResponse::shopName, Comparator.nullsLast(String::compareTo)))
            .toList();
    }

    @Override
    public List<ProductOrderLineResponse> getRecentOrders(UUID workspaceId, UUID productId, int limit) {
        productService.getProduct(workspaceId, productId);
        return permissionEvaluator.visible(orderService.getRecentLinesForProduct(workspaceId, productId,
            Math.max(1, Math.min(limit, MAX_RECENT_ORDERS))), ProductOrderLineResponse::shopId);
    }
}
