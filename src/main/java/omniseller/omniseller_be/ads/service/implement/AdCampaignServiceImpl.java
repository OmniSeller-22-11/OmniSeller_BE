package omniseller.omniseller_be.ads.service.implement;

import omniseller.omniseller_be.ads.dto.request.AdCampaignRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.ads.enums.AdObjective;
import omniseller.omniseller_be.ads.enums.CampaignHealth;
import omniseller.omniseller_be.ads.enums.ChannelAdType;
import omniseller.omniseller_be.ads.repository.AdCampaignRepository;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class AdCampaignServiceImpl implements AdCampaignService {

    private final AdCampaignRepository adCampaignRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final WorkspaceRepository workspaceRepository;
    private final FeatureGateService featureGateService;

    public AdCampaignServiceImpl(AdCampaignRepository adCampaignRepository,
                                 ProductRepository productRepository,
                                 ShopRepository shopRepository,
                                 WorkspaceRepository workspaceRepository,
                                 FeatureGateService featureGateService) {
        this.adCampaignRepository = adCampaignRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.workspaceRepository = workspaceRepository;
        this.featureGateService = featureGateService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdCampaignResponse> getByWorkspace(UUID workspaceId) {
        featureGateService.requireFeature(workspaceId, "ads");
        return adCampaignRepository.findByWorkspaceId(workspaceId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    public AdCampaignResponse create(UUID workspaceId, AdCampaignRequest request) {
        featureGateService.requireFeature(workspaceId, "ads");
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));
        Product product = productRepository.findByIdAndWorkspaceId(request.productId(), workspaceId)
            .orElseThrow(() -> new NotFoundException("Product not found"));
        Shop shop = shopRepository.findByIdAndWorkspaceId(request.shopId(), workspaceId)
            .orElseThrow(() -> new NotFoundException("Shop not found"));

        AdCampaign campaign = new AdCampaign();
        campaign.setWorkspace(workspace);
        campaign.setProduct(product);
        campaign.setShop(shop);
        campaign.setName(request.name());
        campaign.setChannelAdType(ChannelAdType.valueOf(request.channelAdType().toUpperCase()));
        campaign.setObjective(AdObjective.valueOf(request.objective().toUpperCase()));
        campaign.setDailyBudget(request.dailyBudget());
        campaign.setStartDate(request.startDate());
        campaign.setEndDate(request.endDate());
        campaign.setTotalRevenue(0L);
        campaign.setRoasActual(BigDecimal.ZERO);
        campaign.setRoasBreakeven(new BigDecimal("4.1"));
        campaign.setHealthStatus(CampaignHealth.GOOD);
        campaign.setCreatedAt(Instant.now());

        return toResponse(adCampaignRepository.save(campaign));
    }

    @Override
    @Transactional(readOnly = true)
    public AdCampaignResponse getById(UUID workspaceId, UUID campaignId) {
        featureGateService.requireFeature(workspaceId, "ads");
        AdCampaign campaign = adCampaignRepository.findById(campaignId)
            .orElseThrow(() -> new NotFoundException("Campaign not found"));
        if (!campaign.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Campaign not found in this workspace");
        }
        return toResponse(campaign);
    }

    private AdCampaignResponse toResponse(AdCampaign c) {
        return new AdCampaignResponse(
            c.getId(),
            c.getProduct().getId(),
            c.getProduct().getName(),
            c.getShop().getId(),
            c.getShop().getShopName(),
            c.getName(),
            c.getChannelAdType().name().toLowerCase(),
            c.getObjective().name().toLowerCase(),
            c.getDailyBudget(),
            c.getStartDate(),
            c.getEndDate(),
            c.getTotalRevenue(),
            c.getRoasActual(),
            c.getRoasBreakeven(),
            c.getHealthStatus() != null ? c.getHealthStatus().name().toLowerCase() : null,
            c.getCreatedAt()
        );
    }
}
