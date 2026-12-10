package omniseller.omniseller_be.ads.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.ads.config.AdsProperties;
import omniseller.omniseller_be.ads.dto.AdWindowTotals;
import omniseller.omniseller_be.ads.dto.request.AdCampaignRequest;
import omniseller.omniseller_be.ads.dto.request.AdSimulationRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignPerformanceResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignStatsResponse;
import omniseller.omniseller_be.ads.dto.response.AdDailyPoint;
import omniseller.omniseller_be.ads.dto.response.AdEconomicsResponse;
import omniseller.omniseller_be.ads.dto.response.AdWindowStats;
import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.ads.enums.AdObjective;
import omniseller.omniseller_be.ads.enums.CampaignHealth;
import omniseller.omniseller_be.ads.enums.ChannelAdType;
import omniseller.omniseller_be.ads.repository.AdCampaignDailyRepository;
import omniseller.omniseller_be.ads.repository.AdCampaignRepository;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.exception.FeatureNotAvailableException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class AdCampaignServiceImpl implements AdCampaignService {

    private static final String FEATURE = "ads";
    private static final String CAMPAIGN_NOT_FOUND = "Không tìm thấy chiến dịch";
    private static final String MISSING_COST = "Sản phẩm chưa có giá vốn nên chưa tính được ROAS hoà vốn";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int ROAS_SCALE = 2;
    private static final int ORDER_SCALE = 1;

    private final AdCampaignRepository adCampaignRepository;
    private final AdCampaignDailyRepository dailyRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final WorkspaceRepository workspaceRepository;
    private final FeatureGateService featureGateService;
    private final ProductService productService;
    private final CostProfileService costProfileService;
    private final PricingService pricingService;
    private final AdsProperties properties;
    private final PermissionEvaluator permissionEvaluator;

    @Autowired
    public AdCampaignServiceImpl(AdCampaignRepository adCampaignRepository,
                                 AdCampaignDailyRepository dailyRepository,
                                 ProductRepository productRepository,
                                 ShopRepository shopRepository,
                                 WorkspaceRepository workspaceRepository,
                                 FeatureGateService featureGateService,
                                 ProductService productService,
                                 CostProfileService costProfileService,
                                 PricingService pricingService,
                                 AdsProperties properties,
                                 PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.adCampaignRepository = adCampaignRepository;
        this.dailyRepository = dailyRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.workspaceRepository = workspaceRepository;
        this.featureGateService = featureGateService;
        this.productService = productService;
        this.costProfileService = costProfileService;
        this.pricingService = pricingService;
        this.properties = properties;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdCampaignResponse> getByWorkspace(UUID workspaceId) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        return permissionEvaluator.visible(adCampaignRepository.findByWorkspaceId(workspaceId),
                campaign -> campaign.getShop() == null ? null : campaign.getShop().getId()).stream()
            .map(campaign -> {
                AdCampaignStatsResponse stats = stats(campaign);
                Optional<AdEconomicsResponse> economics = economicsFor(workspaceId, campaign, stats);
                return toResponse(campaign, stats, economics.orElse(null), health(stats, economics.orElse(null)));
            })
            .toList();
    }

    @Override
    public AdCampaignResponse create(UUID workspaceId, AdCampaignRequest request) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        permissionEvaluator.requireShop(request.shopId());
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
        campaign.setHealthStatus(CampaignHealth.NO_DATA);
        campaign.setCreatedAt(Instant.now());
        AdCampaign saved = adCampaignRepository.save(campaign);
        AdCampaignStatsResponse stats = stats(saved);
        AdEconomicsResponse economics = economicsFor(workspaceId, saved, stats).orElse(null);
        return toResponse(saved, stats, economics, health(stats, economics));
    }

    @Override
    @Transactional(readOnly = true)
    public AdCampaignResponse getById(UUID workspaceId, UUID campaignId) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        AdCampaign campaign = find(workspaceId, campaignId);
        AdCampaignStatsResponse stats = stats(campaign);
        AdEconomicsResponse economics = economicsFor(workspaceId, campaign, stats).orElse(null);
        return toResponse(campaign, stats, economics, health(stats, economics));
    }

    @Override
    @Transactional(readOnly = true)
    public AdCampaignStatsResponse getStats(UUID workspaceId, UUID campaignId) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        return stats(find(workspaceId, campaignId));
    }

    @Override
    @Transactional(readOnly = true)
    public AdCampaignPerformanceResponse getPerformance(UUID workspaceId, UUID campaignId) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        AdCampaign campaign = find(workspaceId, campaignId);
        AdCampaignStatsResponse stats = stats(campaign);
        List<AdDailyPoint> daily = stats.asOf() == null ? List.of()
            : dailyRepository.findByCampaignIdAndStatDateBetweenOrderByStatDate(campaign.getId(),
                    stats.asOf().minusDays(properties.longWindowDays() - 1L), stats.asOf()).stream()
                .map(day -> new AdDailyPoint(day.getStatDate(), day.getSpend(), day.getGmv(), day.getOrders(),
                    roas(day.getGmv(), day.getSpend())))
                .toList();
        String note = null;
        AdEconomicsResponse economics = null;
        try {
            economics = economics(workspaceId, campaign.getProduct().getId(), campaign.getShop().getId(),
                stats.dailyBudget(), stats.shortWindow().roas(), null);
        } catch (BadRequestException ex) {
            note = ex.getMessage();
        }
        return new AdCampaignPerformanceResponse(stats, daily, economics, health(stats, economics).toJson(), note);
    }

    @Override
    @Transactional(readOnly = true)
    public AdEconomicsResponse simulate(UUID workspaceId, AdSimulationRequest request) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        permissionEvaluator.requireShop(request.shopId());
        return economics(workspaceId, request.productId(), request.shopId(), request.dailyBudget(), request.roas(),
            request.targetMarginPct());
    }

    private AdCampaign find(UUID workspaceId, UUID campaignId) {
        AdCampaign campaign = adCampaignRepository.findById(campaignId)
            .orElseThrow(() -> new NotFoundException(CAMPAIGN_NOT_FOUND));
        if (!campaign.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException(CAMPAIGN_NOT_FOUND);
        }
        permissionEvaluator.requireShop(campaign.getShop() == null ? null : campaign.getShop().getId());
        return campaign;
    }

    private AdCampaignStatsResponse stats(AdCampaign campaign) {
        Optional<LocalDate> last = dailyRepository.lastStatDate(campaign.getId());
        LocalDate today = LocalDate.now(ZoneId.of(properties.zone()));
        LocalDate asOf = last.map(date -> date.isAfter(today) ? today : date).orElse(null);
        AdWindowStats shortWindow = window(campaign.getId(), asOf, properties.shortWindowDays());
        AdWindowStats longWindow = window(campaign.getId(), asOf, properties.longWindowDays());
        long budget = campaign.getDailyBudget() == null ? 0 : campaign.getDailyBudget();
        return new AdCampaignStatsResponse(
            campaign.getId(),
            campaign.getName(),
            campaign.getProduct().getId(),
            campaign.getShop().getId(),
            campaign.getChannelAdType().toJson(),
            budget,
            scaleBudget(budget, -properties.budgetStepPct()),
            scaleBudget(budget, properties.budgetStepPct()),
            asOf,
            asOf == null ? null : (int) ChronoUnit.DAYS.between(asOf, today),
            asOf != null && ChronoUnit.DAYS.between(asOf, today) > properties.staleAfterDays(),
            shortWindow,
            longWindow);
    }

    private AdWindowStats window(UUID campaignId, LocalDate asOf, int days) {
        if (asOf == null) {
            return new AdWindowStats(days, 0, 0, 0, 0, null);
        }
        AdWindowTotals totals = dailyRepository.totals(campaignId, asOf.minusDays(days - 1L), asOf);
        return new AdWindowStats(days, totals.days().intValue(), totals.spend(), totals.gmv(), totals.orders(),
            roas(totals.gmv(), totals.spend()));
    }

    private long scaleBudget(long budget, int stepPct) {
        long rounding = Math.max(1, properties.budgetRounding());
        BigDecimal scaled = BigDecimal.valueOf(budget).multiply(BigDecimal.valueOf(100L + stepPct))
            .divide(HUNDRED.multiply(BigDecimal.valueOf(rounding)), 0, RoundingMode.HALF_UP);
        return Math.max(0, scaled.longValue() * rounding);
    }

    private Optional<AdEconomicsResponse> economicsFor(UUID workspaceId, AdCampaign campaign,
                                                       AdCampaignStatsResponse stats) {
        try {
            return Optional.of(economics(workspaceId, campaign.getProduct().getId(), campaign.getShop().getId(),
                stats.dailyBudget(), stats.shortWindow().roas(), null));
        } catch (BadRequestException | FeatureNotAvailableException | FeatureLockedException ex) {
            return Optional.empty();
        }
    }

    private AdEconomicsResponse economics(UUID workspaceId, UUID productId, UUID shopId, long dailyBudget,
                                          BigDecimal roas, BigDecimal targetMarginPct) {
        ProductResponse product = productService.getProduct(workspaceId, productId);
        if (product.costOfGoods() == null || product.price() == null || product.price() <= 0) {
            throw new BadRequestException(MISSING_COST);
        }
        BigDecimal target = targetMarginPct == null ? properties.defaultTargetMarginPct() : targetMarginPct;
        Long shipping = shippingCost(workspaceId, productId, shopId);
        PricingResponse pricing = pricingService.calculate(workspaceId, new PricingRequest(shopId, product.price(),
            product.costOfGoods(), shipping, null, null, null, null, null, target));
        long price = pricing.breakdown().price();
        long margin = pricing.breakdown().contributionMargin();
        Long gmv = null;
        BigDecimal orders = null;
        Long profit = null;
        Long periodProfit = null;
        Boolean profitable = null;
        if (roas != null) {
            BigDecimal expectedGmv = BigDecimal.valueOf(dailyBudget).multiply(roas);
            gmv = expectedGmv.setScale(0, RoundingMode.HALF_UP).longValue();
            orders = expectedGmv.divide(BigDecimal.valueOf(price), ORDER_SCALE, RoundingMode.HALF_UP);
            BigDecimal dailyProfit = expectedGmv.multiply(BigDecimal.valueOf(margin))
                .divide(BigDecimal.valueOf(price), 0, RoundingMode.HALF_UP)
                .subtract(BigDecimal.valueOf(dailyBudget));
            profit = dailyProfit.longValue();
            periodProfit = profit * properties.projectionDays();
            profitable = profit >= 0;
        }
        return new AdEconomicsResponse(
            price,
            margin,
            pricing.breakdown().contributionMarginPct(),
            pricing.breakdown().breakevenRoas(),
            pricing.targetRoas(),
            target,
            dailyBudget,
            roas,
            gmv,
            orders,
            profit,
            periodProfit,
            properties.projectionDays(),
            profitable,
            pricing.missingFeeTypes().stream().map(type -> type.toJson()).toList());
    }

    private Long shippingCost(UUID workspaceId, UUID productId, UUID shopId) {
        try {
            return costProfileService.getByProduct(workspaceId, productId).stream()
                .filter(profile -> shopId.equals(profile.shopId()))
                .map(CostProfileResponse::shippingCost)
                .findFirst()
                .orElse(null);
        } catch (FeatureNotAvailableException | FeatureLockedException ex) {
            return null;
        }
    }

    private static CampaignHealth health(AdCampaignStatsResponse stats, AdEconomicsResponse economics) {
        BigDecimal roas = stats.shortWindow().roas();
        if (roas == null || economics == null) {
            return CampaignHealth.NO_DATA;
        }
        if (economics.breakevenRoas() == null || roas.compareTo(economics.breakevenRoas()) < 0) {
            return CampaignHealth.BELOW_BREAKEVEN;
        }
        if (economics.targetRoas() == null || roas.compareTo(economics.targetRoas()) < 0) {
            return CampaignHealth.BELOW_TARGET;
        }
        return CampaignHealth.GOOD;
    }

    private static BigDecimal roas(long gmv, long spend) {
        return spend <= 0 ? null : BigDecimal.valueOf(gmv).divide(BigDecimal.valueOf(spend), ROAS_SCALE,
            RoundingMode.HALF_UP);
    }

    private static AdCampaignResponse toResponse(AdCampaign c, AdCampaignStatsResponse stats,
                                                 AdEconomicsResponse economics, CampaignHealth health) {
        return new AdCampaignResponse(
            c.getId(),
            c.getProduct().getId(),
            c.getProduct().getName(),
            c.getShop().getId(),
            c.getShop().getShopName(),
            c.getName(),
            c.getChannelAdType().toJson(),
            c.getObjective().toJson(),
            c.getDailyBudget(),
            c.getStartDate(),
            c.getEndDate(),
            stats.longWindow().gmv(),
            stats.shortWindow().roas(),
            economics == null ? null : economics.breakevenRoas(),
            health.toJson(),
            c.getCreatedAt(),
            economics == null ? null : economics.targetRoas(),
            stats.shortWindow(),
            stats.longWindow(),
            stats.asOf());
    }
}
