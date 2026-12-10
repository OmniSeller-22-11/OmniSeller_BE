package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.shop.dto.request.ShopRequest;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ShopServiceImpl implements ShopService {

    private final ShopRepository shopRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final WorkspaceRepository workspaceRepository;
    private final PermissionEvaluator permissionEvaluator;

    public ShopServiceImpl(ShopRepository shopRepository,
                           SubscriptionRepository subscriptionRepository,
                           WorkspaceRepository workspaceRepository,
                           PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.shopRepository = shopRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.workspaceRepository = workspaceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopResponse> getShops(UUID workspaceId) {
        return permissionEvaluator.visible(shopRepository.findByWorkspaceId(workspaceId), Shop::getId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    public ShopResponse connectShop(UUID workspaceId, ShopRequest request) {
        Subscription sub = subscriptionRepository.findByWorkspaceId(workspaceId)
            .orElseThrow(() -> new NotFoundException("Subscription not found"));

        long currentCount = shopRepository.countByWorkspaceId(workspaceId);
        if (currentCount >= sub.getPlan().getMaxShops()) {
            throw new ForbiddenException("Đã đạt giới hạn số gian hàng của gói hiện tại (" + sub.getPlan().getMaxShops() + ")");
        }

        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));

        Channel channel = Channel.valueOf(request.channel().toUpperCase());

        Shop shop = new Shop();
        shop.setWorkspace(workspace);
        shop.setChannel(channel);
        shop.setShopName(request.shopName());
        shop.setExternalShopId(request.externalShopId());
        shop.setConnectionStatus(ConnectionStatus.CONNECTED);
        shop.setProductCount(0);
        shop.setLastSyncedAt(Instant.now());

        shop = shopRepository.save(shop);
        return toResponse(shop);
    }

    @Override
    public void disconnectShop(UUID workspaceId, UUID shopId) {
        Shop shop = findShop(workspaceId, shopId);
        shopRepository.delete(shop);
    }

    @Override
    public ShopResponse reconnectShop(UUID workspaceId, UUID shopId) {
        Shop shop = findShop(workspaceId, shopId);
        shop.setConnectionStatus(ConnectionStatus.CONNECTED);
        shop.setLastSyncedAt(Instant.now());
        shop = shopRepository.save(shop);
        return toResponse(shop);
    }

    private Shop findShop(UUID workspaceId, UUID shopId) {
        Shop shop = shopRepository.findById(shopId)
            .orElseThrow(() -> new NotFoundException("Shop not found"));
        if (!shop.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Shop not found in this workspace");
        }
        return shop;
    }

    private ShopResponse toResponse(Shop shop) {
        return new ShopResponse(
            shop.getId(),
            shop.getChannel().name().toLowerCase(),
            shop.getShopName(),
            shop.getExternalShopId(),
            shop.getConnectionStatus().name().toLowerCase(),
            shop.getLastSyncedAt(),
            shop.getProductCount()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ShopPricingProfile getPricingProfile(UUID workspaceId, UUID shopId) {
        Shop shop = shopRepository.findByIdAndWorkspaceId(shopId, workspaceId)
            .orElseThrow(() -> new NotFoundException("Shop not found"));
        return new ShopPricingProfile(shop.getId(), shop.getChannel(), shop.getShopType(), shop.getBusinessEntity());
    }
}
