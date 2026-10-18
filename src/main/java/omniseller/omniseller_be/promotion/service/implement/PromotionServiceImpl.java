package omniseller.omniseller_be.promotion.service.implement;

import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.promotion.dto.request.PromotionRequest;
import omniseller.omniseller_be.promotion.dto.response.PromotionResponse;
import omniseller.omniseller_be.promotion.entity.Promotion;
import omniseller.omniseller_be.promotion.enums.DiscountMode;
import omniseller.omniseller_be.promotion.enums.PromoType;
import omniseller.omniseller_be.promotion.enums.PromotionStatus;
import omniseller.omniseller_be.promotion.repository.PromotionRepository;
import omniseller.omniseller_be.promotion.service.PromotionService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PromotionServiceImpl implements PromotionService {

    private final PromotionRepository promotionRepository;
    private final WorkspaceRepository workspaceRepository;
    private final ShopRepository shopRepository;
    private final FeatureGateService featureGateService;

    public PromotionServiceImpl(PromotionRepository promotionRepository,
                                WorkspaceRepository workspaceRepository,
                                ShopRepository shopRepository,
                                FeatureGateService featureGateService) {
        this.promotionRepository = promotionRepository;
        this.workspaceRepository = workspaceRepository;
        this.shopRepository = shopRepository;
        this.featureGateService = featureGateService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromotionResponse> getByWorkspace(UUID workspaceId) {
        featureGateService.requireFeature(workspaceId, "promotion");
        return promotionRepository.findByWorkspaceId(workspaceId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    public PromotionResponse create(UUID workspaceId, PromotionRequest request) {
        featureGateService.requireFeature(workspaceId, "promotion");
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));
        List<String> appliedShopIds = request.appliedShopIds() != null ? request.appliedShopIds() : List.of();
        for (String shopId : appliedShopIds) {
            try {
                if (shopRepository.findByIdAndWorkspaceId(UUID.fromString(shopId), workspaceId).isEmpty()) {
                    throw new NotFoundException("Shop not found in this workspace");
                }
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Invalid shop ID");
            }
        }

        Promotion promo = new Promotion();
        promo.setWorkspace(workspace);
        promo.setPromoType(PromoType.valueOf(request.promoType().toUpperCase()));
        promo.setDiscountMode(DiscountMode.valueOf(request.discountMode().toUpperCase()));
        promo.setDiscountValue(request.discountValue());
        promo.setMaxDiscount(request.maxDiscount());
        promo.setMinOrderValue(request.minOrderValue());
        promo.setStartsAt(request.startsAt());
        promo.setEndsAt(request.endsAt());
        promo.setAppliedShopIds(appliedShopIds);
        promo.setStatus(PromotionStatus.ACTIVE);
        promo.setCreatedAt(Instant.now());

        return toResponse(promotionRepository.save(promo));
    }

    @Override
    @Transactional(readOnly = true)
    public PromotionResponse getById(UUID workspaceId, UUID promotionId) {
        featureGateService.requireFeature(workspaceId, "promotion");
        Promotion promo = promotionRepository.findById(promotionId)
            .orElseThrow(() -> new NotFoundException("Promotion not found"));
        if (!promo.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Promotion not found in this workspace");
        }
        return toResponse(promo);
    }

    private PromotionResponse toResponse(Promotion p) {
        return new PromotionResponse(
            p.getId(),
            p.getPromoType().name().toLowerCase(),
            p.getDiscountMode().name().toLowerCase(),
            p.getDiscountValue(),
            p.getMaxDiscount(),
            p.getMinOrderValue(),
            p.getStartsAt(),
            p.getEndsAt(),
            p.getAppliedShopIds(),
            p.getStatus().name().toLowerCase(),
            p.getCreatedAt()
        );
    }
}
