package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.dto.request.CostProfileRequest;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;
import omniseller.omniseller_be.product.entity.CostProfile;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.repository.CostProfileRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class CostProfileServiceImpl implements CostProfileService {

    private final CostProfileRepository costProfileRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final FeatureGateService featureGateService;
    private final PermissionEvaluator permissionEvaluator;

    public CostProfileServiceImpl(CostProfileRepository costProfileRepository,
                                  ProductRepository productRepository,
                                  ShopRepository shopRepository,
                                  FeatureGateService featureGateService,
                                  PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.costProfileRepository = costProfileRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.featureGateService = featureGateService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CostProfileResponse> getByWorkspace(UUID workspaceId) {
        featureGateService.requireFeature(workspaceId, "pricing");
        return permissionEvaluator.visible(costProfileRepository.findByProductWorkspaceId(workspaceId),
                profile -> profile.getShop().getId()).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CostProfileResponse> getByProduct(UUID workspaceId, UUID productId) {
        featureGateService.requireFeature(workspaceId, "pricing");
        return permissionEvaluator.visible(costProfileRepository.findByProductId(productId),
                profile -> profile.getShop().getId()).stream()
            .filter(profile -> profile.getProduct().getWorkspace().getId().equals(workspaceId))
            .map(this::toResponse)
            .toList();
    }

    @Override
    public CostProfileResponse upsert(UUID workspaceId, CostProfileRequest request) {
        featureGateService.requireFeature(workspaceId, "pricing");
        permissionEvaluator.requireShop(request.shopId());
        Product product = productRepository.findByIdAndWorkspaceId(request.productId(), workspaceId)
            .orElseThrow(() -> new NotFoundException("Product not found"));

        Shop shop = shopRepository.findByIdAndWorkspaceId(request.shopId(), workspaceId)
            .orElseThrow(() -> new NotFoundException("Shop not found"));

        CostProfile cp = costProfileRepository.findByProductIdAndShopId(request.productId(), request.shopId())
            .orElseGet(() -> {
                CostProfile n = new CostProfile();
                n.setProduct(product);
                n.setShop(shop);
                return n;
            });

        cp.setPlatformFeePct(request.platformFeePct());
        cp.setShippingCost(request.shippingCost());
        cp.setAdCostPerOrder(request.adCostPerOrder());
        cp.setUpdatedAt(Instant.now());

        long price = product.getPrice();
        long platformFee = BigDecimal.valueOf(price).multiply(request.platformFeePct())
            .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).longValue();
        long cogs = product.getCostOfGoods() != null ? product.getCostOfGoods() : 0;
        long netProfit = price - cogs - platformFee - request.shippingCost() - request.adCostPerOrder();
        cp.setNetProfit(netProfit);
        cp.setNetMarginPct(price > 0 ? BigDecimal.valueOf(netProfit * 100).divide(BigDecimal.valueOf(price), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        cp.setBreakevenPrice(cogs + platformFee + request.shippingCost() + request.adCostPerOrder());

        return toResponse(costProfileRepository.save(cp));
    }

    private CostProfileResponse toResponse(CostProfile cp) {
        return new CostProfileResponse(
            cp.getId(),
            cp.getProduct().getId(),
            cp.getProduct().getName(),
            cp.getProduct().getSku(),
            cp.getShop().getId(),
            cp.getShop().getShopName(),
            cp.getPlatformFeePct(),
            cp.getShippingCost(),
            cp.getAdCostPerOrder(),
            cp.getNetProfit(),
            cp.getNetMarginPct(),
            cp.getBreakevenPrice(),
            cp.getUpdatedAt()
        );
    }
}
