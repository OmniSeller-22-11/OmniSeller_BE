package omniseller.omniseller_be.promotion.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.exception.FeatureNotAvailableException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.promotion.config.PromotionProperties;
import omniseller.omniseller_be.promotion.dto.request.PromotionRequest;
import omniseller.omniseller_be.promotion.dto.request.PromotionSimulationRequest;
import omniseller.omniseller_be.promotion.dto.response.PromotionCheck;
import omniseller.omniseller_be.promotion.dto.response.PromotionResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSimulationResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSkuResult;
import omniseller.omniseller_be.promotion.entity.Promotion;
import omniseller.omniseller_be.promotion.enums.DiscountMode;
import omniseller.omniseller_be.promotion.enums.ImpactLabel;
import omniseller.omniseller_be.promotion.enums.PromoType;
import omniseller.omniseller_be.promotion.enums.PromotionStatus;
import omniseller.omniseller_be.promotion.repository.PromotionRepository;
import omniseller.omniseller_be.promotion.service.PromotionService;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class PromotionServiceImpl implements PromotionService {

    private static final String SHOP_DENIED = "Bạn không được giao gian hàng của khuyến mãi này";

    private static final String FEATURE = "promotion";
    private static final String NOT_FOUND = "Không tìm thấy khuyến mãi";
    private static final String NO_SHOP = "Khuyến mãi chưa gắn gian hàng nên chưa tính được lãi";
    private static final String CRITICAL = "critical";
    private static final String WARNING = "warning";
    private static final String INFO = "info";
    private static final String NO_COST = "no_cost";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_PERCENT = BigDecimal.valueOf(90);
    private static final Set<PromotionStatus> OPEN_STATUSES = Set.of(PromotionStatus.DRAFT, PromotionStatus.ACTIVE);

    private final PromotionRepository promotionRepository;
    private final WorkspaceRepository workspaceRepository;
    private final ShopRepository shopRepository;
    private final FeatureGateService featureGateService;
    private final ProductService productService;
    private final CostProfileService costProfileService;
    private final PricingService pricingService;
    private final PromotionProperties properties;
    private final PermissionEvaluator permissionEvaluator;

    @Autowired
    public PromotionServiceImpl(PromotionRepository promotionRepository,
                                WorkspaceRepository workspaceRepository,
                                ShopRepository shopRepository,
                                FeatureGateService featureGateService,
                                ProductService productService,
                                CostProfileService costProfileService,
                                PricingService pricingService,
                                PromotionProperties properties,
                                PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.promotionRepository = promotionRepository;
        this.workspaceRepository = workspaceRepository;
        this.shopRepository = shopRepository;
        this.featureGateService = featureGateService;
        this.productService = productService;
        this.costProfileService = costProfileService;
        this.pricingService = pricingService;
        this.properties = properties;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromotionResponse> getByWorkspace(UUID workspaceId) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        List<Promotion> promotions = promotionRepository.findByWorkspaceId(workspaceId).stream()
            .filter(this::visible)
            .toList();
        Catalog catalog = promotions.stream().anyMatch(promo -> !promo.getAppliedShopIds().isEmpty())
            ? catalog(workspaceId, List.of()) : null;
        return promotions.stream()
            .map(promo -> toResponse(promo, summary(workspaceId, promo, catalog, promotions)))
            .toList();
    }

    @Override
    public PromotionResponse create(UUID workspaceId, PromotionRequest request) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));
        List<String> appliedShopIds = request.appliedShopIds() != null ? request.appliedShopIds() : List.of();
        appliedShopIds.forEach(shopId -> permissionEvaluator.requireShop(parseShop(shopId)));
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
        promo.setPromoType(PromoType.valueOf(request.promoType().toUpperCase(Locale.ROOT)));
        promo.setDiscountMode(DiscountMode.valueOf(request.discountMode().toUpperCase(Locale.ROOT)));
        promo.setDiscountValue(request.discountValue());
        promo.setMaxDiscount(request.maxDiscount());
        promo.setMinOrderValue(request.minOrderValue());
        promo.setStartsAt(request.startsAt());
        promo.setEndsAt(request.endsAt());
        promo.setAppliedShopIds(appliedShopIds);
        promo.setUsageLimit(request.usageLimit());
        promo.setPlatformVoucherCost(request.platformVoucherCost() == null ? 0L : request.platformVoucherCost());
        promo.setStatus(PromotionStatus.DRAFT);
        promo.setCreatedAt(Instant.now());
        Promotion saved = promotionRepository.save(promo);
        return toResponse(saved, summary(workspaceId, saved, null, promotionRepository.findByWorkspaceId(workspaceId)));
    }

    @Override
    @Transactional(readOnly = true)
    public PromotionResponse getById(UUID workspaceId, UUID promotionId) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        Promotion promo = find(workspaceId, promotionId);
        return toResponse(promo, summary(workspaceId, promo, null, promotionRepository.findByWorkspaceId(workspaceId)));
    }

    @Override
    @Transactional(readOnly = true)
    public PromotionSimulationResponse simulate(UUID workspaceId, PromotionSimulationRequest request) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        Scenario scenario = new Scenario(
            parse(PromoType.class, request.promoType()),
            parse(DiscountMode.class, request.discountMode()),
            request.discountValue(),
            request.maxDiscount(),
            request.minOrderValue(),
            request.usageLimit(),
            request.platformVoucherCost() == null ? 0L : request.platformVoucherCost(),
            request.startsAt(),
            request.endsAt(),
            request.shopId(),
            request.targetMarginPct() == null ? properties.defaultTargetMarginPct() : request.targetMarginPct(),
            request.excludePromotionId(),
            true);
        List<UUID> productIds = request.productIds() == null ? List.of() : request.productIds();
        return run(workspaceId, scenario, catalog(workspaceId, productIds),
            promotionRepository.findByWorkspaceId(workspaceId));
    }

    @Override
    @Transactional(readOnly = true)
    public PromotionSimulationResponse simulateSaved(UUID workspaceId, UUID promotionId, UUID shopId) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        Promotion promo = find(workspaceId, promotionId);
        UUID shop = shopId != null ? shopId : firstShop(promo);
        if (shop == null) {
            throw new BadRequestException(NO_SHOP);
        }
        return run(workspaceId, scenario(promo, shop), catalog(workspaceId, List.of()),
            promotionRepository.findByWorkspaceId(workspaceId));
    }

    private boolean visible(Promotion promotion) {
        return permissionEvaluator.shopScope()
            .map(scope -> promotion.getAppliedShopIds().isEmpty() || promotion.getAppliedShopIds().stream()
                .map(PromotionServiceImpl::parseShop)
                .anyMatch(scope::contains))
            .orElse(true);
    }

    private static UUID parseShop(String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private Promotion find(UUID workspaceId, UUID promotionId) {
        Promotion promo = promotionRepository.findById(promotionId)
            .orElseThrow(() -> new NotFoundException(NOT_FOUND));
        if (!promo.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException(NOT_FOUND);
        }
        if (!visible(promo)) {
            throw new ForbiddenException(SHOP_DENIED);
        }
        return promo;
    }

    private Scenario scenario(Promotion promo, UUID shopId) {
        return new Scenario(promo.getPromoType(), promo.getDiscountMode(), promo.getDiscountValue(),
            promo.getMaxDiscount(), promo.getMinOrderValue(), promo.getUsageLimit(),
            promo.getPlatformVoucherCost() == null ? 0L : promo.getPlatformVoucherCost(), promo.getStartsAt(),
            promo.getEndsAt(), shopId, properties.defaultTargetMarginPct(), promo.getId(),
            promo.getStatus() == PromotionStatus.DRAFT);
    }

    private Summary summary(UUID workspaceId, Promotion promo, Catalog catalog, List<Promotion> all) {
        UUID shop = firstShop(promo);
        if (shop == null) {
            return Summary.EMPTY;
        }
        try {
            PromotionSimulationResponse result = run(workspaceId, scenario(promo, shop),
                catalog == null ? catalog(workspaceId, List.of()) : catalog, all);
            return new Summary(result.skuCount(), result.lossSkuCount(), result.lowSkuCount());
        } catch (BadRequestException | FeatureNotAvailableException | FeatureLockedException ex) {
            return Summary.EMPTY;
        }
    }

    private Catalog catalog(UUID workspaceId, List<UUID> productIds) {
        Set<UUID> wanted = new HashSet<>(productIds);
        List<ProductResponse> products = productService.getProducts(workspaceId, null,
                PageRequest.of(0, properties.maxSkus())).getContent().stream()
            .filter(product -> wanted.isEmpty() || wanted.contains(product.id()))
            .filter(product -> product.price() != null && product.price() > 0)
            .toList();
        Map<String, Long> shipping = new HashMap<>();
        try {
            for (CostProfileResponse profile : costProfileService.getByWorkspace(workspaceId)) {
                shipping.put(profile.productId() + "|" + profile.shopId(), profile.shippingCost());
            }
        } catch (FeatureNotAvailableException | FeatureLockedException ex) {
            shipping.clear();
        }
        return new Catalog(products, shipping);
    }

    private PromotionSimulationResponse run(UUID workspaceId, Scenario scenario, Catalog catalog,
                                            List<Promotion> all) {
        List<ProductResponse> costed = catalog.products().stream().filter(product -> product.costOfGoods() != null)
            .toList();
        List<Line> lines = costed.stream().map(product -> line(product, scenario, catalog)).toList();
        List<PricingResponse> before = pricingService.calculateAll(workspaceId, scenario.shopId(),
            lines.stream().map(line -> line.request(0L, 0L, 0L, scenario)).toList());
        List<PricingResponse> base = pricingService.calculateAll(workspaceId, scenario.shopId(),
            lines.stream().map(line -> line.request(0L, 0L, scenario.platformCost(), scenario)).toList());
        List<PricingResponse> after = pricingService.calculateAll(workspaceId, scenario.shopId(),
            lines.stream().map(line -> scenario.type() == PromoType.FLASH_SALE
                ? line.request(line.discount(), 0L, scenario.platformCost(), scenario)
                : line.request(0L, line.discount(), scenario.platformCost(), scenario)).toList());

        List<PromotionSkuResult> results = new ArrayList<>();
        BigDecimal safePercent = null;
        Long safeAmount = null;
        int loss = 0;
        int low = 0;
        long maxDiscount = 0;
        Set<String> missingFees = new HashSet<>();
        for (int index = 0; index < lines.size(); index++) {
            Line line = lines.get(index);
            PricingResponse afterPricing = after.get(index);
            long profitBefore = before.get(index).breakdown().contributionMargin();
            long profitAfter = afterPricing.breakdown().contributionMargin();
            BigDecimal marginAfter = afterPricing.breakdown().contributionMarginPct();
            ImpactLabel impact = profitAfter < 0 ? ImpactLabel.LOSS
                : marginAfter.compareTo(scenario.target()) < 0 ? ImpactLabel.LOW : ImpactLabel.GOOD;
            loss += impact == ImpactLabel.LOSS ? 1 : 0;
            low += impact == ImpactLabel.LOW ? 1 : 0;
            maxDiscount = Math.max(maxDiscount, line.discount());
            afterPricing.missingFeeTypes().forEach(type -> missingFees.add(type.toJson()));
            ProductResponse product = line.product();
            results.add(new PromotionSkuResult(product.id(), product.sku(), product.name(), product.price(),
                product.costOfGoods(), line.units(), line.orderValue(), line.discount(), profitBefore, profitAfter,
                marginAfter, impact.toJson()));
            long headroom = headroom(scenario, line, base.get(index));
            BigDecimal percent = BigDecimal.valueOf(headroom).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(scenario.type() == PromoType.FLASH_SALE ? product.price() : line.orderValue()),
                    0, RoundingMode.FLOOR);
            safePercent = safePercent == null || percent.compareTo(safePercent) < 0 ? percent : safePercent;
            safeAmount = safeAmount == null ? headroom : Math.min(safeAmount, headroom);
        }
        catalog.products().stream().filter(product -> product.costOfGoods() == null)
            .forEach(product -> results.add(new PromotionSkuResult(product.id(), product.sku(), product.name(),
                product.price(), null, 1, product.price(), 0, null, null, null, NO_COST)));
        results.sort(Comparator.comparing((PromotionSkuResult result) -> result.profitAfter() == null)
            .thenComparing(result -> result.profitAfter() == null ? 0L : result.profitAfter()));

        BigDecimal safeValue = null;
        Long safeCap = null;
        if (safeAmount != null) {
            long rounded = roundDown(safeAmount);
            safeValue = scenario.mode() == DiscountMode.PERCENT ? safePercent.max(BigDecimal.ZERO).min(MAX_PERCENT)
                : BigDecimal.valueOf(rounded);
            safeCap = scenario.mode() == DiscountMode.PERCENT ? rounded : null;
        }
        int missingCost = catalog.products().size() - costed.size();
        Long budget = scenario.usageLimit() == null || lines.isEmpty() ? null
            : (maxDiscount + scenario.platformCost()) * scenario.usageLimit();
        List<PromotionCheck> checks = checks(scenario, catalog, loss, low, missingCost, missingFees, all);
        return new PromotionSimulationResponse(scenario.shopId(), scenario.type().toJson(), scenario.mode().toJson(),
            scenario.value(), scenario.maxDiscount(), scenario.minOrder(), scenario.usageLimit(), scenario.platformCost(),
            scenario.target(), List.copyOf(results), checks, lines.size(), loss, low, missingCost,
            lines.isEmpty() ? null : maxDiscount, budget, safeValue, safeCap, missingFees.stream().sorted().toList());
    }

    private Line line(ProductResponse product, Scenario scenario, Catalog catalog) {
        int units = 1;
        if (scenario.type() != PromoType.FLASH_SALE && scenario.minOrder() != null && scenario.minOrder() > 0) {
            units = (int) Math.max(1, Math.ceilDiv(scenario.minOrder(), product.price()));
        }
        long orderValue = product.price() * units;
        long discount;
        if (scenario.mode() == DiscountMode.PERCENT) {
            long base = scenario.type() == PromoType.FLASH_SALE ? product.price() : orderValue;
            discount = BigDecimal.valueOf(base).multiply(scenario.value())
                .divide(HUNDRED, 0, RoundingMode.HALF_UP).longValue();
            if (scenario.maxDiscount() != null && scenario.maxDiscount() > 0) {
                discount = Math.min(discount, scenario.maxDiscount());
            }
        } else {
            discount = scenario.value().setScale(0, RoundingMode.HALF_UP).longValue();
        }
        discount = Math.max(0, Math.min(discount, orderValue - 1));
        Long shipping = catalog.shipping().get(product.id() + "|" + scenario.shopId());
        return new Line(product, units, orderValue, discount, shipping == null ? 0L : shipping);
    }

    private static long headroom(Scenario scenario, Line line, PricingResponse base) {
        if (scenario.type() == PromoType.FLASH_SALE) {
            Long breakeven = base.breakevenPrice();
            return breakeven == null ? 0 : Math.max(0, line.product().price() - breakeven);
        }
        return Math.max(0, base.breakdown().contributionMargin());
    }

    private long roundDown(long amount) {
        long rounding = Math.max(1, properties.rounding());
        return Math.max(0, amount / rounding * rounding);
    }

    private List<PromotionCheck> checks(Scenario scenario, Catalog catalog, int loss, int low, int missingCost,
                                        Set<String> missingFees, List<Promotion> all) {
        List<PromotionCheck> checks = new ArrayList<>();
        Instant now = Instant.now();
        if (scenario.startsAt() != null && scenario.endsAt() != null) {
            if (!scenario.endsAt().isAfter(scenario.startsAt())) {
                checks.add(new PromotionCheck("time.invalid", CRITICAL, "Thời gian kết thúc phải sau thời gian bắt đầu"));
            } else if (Duration.between(scenario.startsAt(), scenario.endsAt()).toDays() > properties.maxDays()) {
                checks.add(new PromotionCheck("time.long", INFO,
                    "Chương trình kéo dài hơn một tháng, nên chia đợt để theo dõi lãi"));
            }
            if (scenario.draft() && scenario.startsAt().isBefore(now)) {
                checks.add(new PromotionCheck("time.started", WARNING, "Thời gian bắt đầu đã qua"));
            }
        }
        if (loss > 0) {
            checks.add(new PromotionCheck("promo.loss_skus", CRITICAL, "%d SKU lỗ sau khuyến mãi".formatted(loss)));
        }
        if (low > 0) {
            checks.add(new PromotionCheck("promo.low_skus", WARNING,
                "%d SKU còn lãi nhưng biên dưới mục tiêu".formatted(low)));
        }
        if (scenario.usageLimit() == null) {
            checks.add(new PromotionCheck("limit.missing", WARNING,
                "Chưa đặt giới hạn lượt dùng nên tổng chi khuyến mãi không có trần"));
        }
        if (scenario.type() != PromoType.FLASH_SALE && scenario.mode() == DiscountMode.PERCENT
            && scenario.maxDiscount() == null) {
            checks.add(new PromotionCheck("cap.missing", WARNING, "Giảm theo phần trăm nhưng chưa đặt mức giảm tối đa"));
        }
        if (scenario.mode() == DiscountMode.PERCENT
            && scenario.value().compareTo(BigDecimal.valueOf(properties.deepDiscountPct())) > 0) {
            checks.add(new PromotionCheck("discount.deep", WARNING,
                "Mức giảm quá sâu, dễ làm lỗ và kéo giá tham chiếu xuống"));
        }
        if (scenario.type() != PromoType.FLASH_SALE && scenario.minOrder() != null) {
            long highest = catalog.products().stream().mapToLong(ProductResponse::price).max().orElse(0);
            if (highest > 0 && scenario.minOrder() > highest * properties.highMinOrderMultiple()) {
                checks.add(new PromotionCheck("min_order.high", INFO,
                    "Đơn tối thiểu cao hơn nhiều so với giá sản phẩm đắt nhất, ít đơn đạt điều kiện"));
            }
        }
        long overlaps = all.stream()
            .filter(other -> !other.getId().equals(scenario.excludeId()))
            .filter(other -> OPEN_STATUSES.contains(other.getStatus()))
            .filter(other -> other.getAppliedShopIds().contains(scenario.shopId().toString()))
            .filter(other -> scenario.startsAt() != null && scenario.endsAt() != null
                && other.getStartsAt().isBefore(scenario.endsAt()) && other.getEndsAt().isAfter(scenario.startsAt()))
            .count();
        if (overlaps > 0) {
            checks.add(new PromotionCheck("promo.overlap", WARNING,
                "Trùng thời gian với %d khuyến mãi khác ở gian hàng này, mức giảm có thể cộng dồn".formatted(overlaps)));
        }
        if (missingCost > 0) {
            checks.add(new PromotionCheck("cost.missing", INFO,
                "%d sản phẩm chưa có giá vốn nên chưa tính được lãi".formatted(missingCost)));
        }
        if (!missingFees.isEmpty()) {
            checks.add(new PromotionCheck("fees.missing", WARNING,
                "Bảng phí còn thiếu: %s".formatted(String.join(", ", missingFees.stream().sorted().toList()))));
        }
        return List.copyOf(checks);
    }

    private static UUID firstShop(Promotion promo) {
        List<String> shops = promo.getAppliedShopIds();
        if (shops == null || shops.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(shops.getFirst());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value) {
        try {
            return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Giá trị không hợp lệ: " + value);
        }
    }

    private static PromotionResponse toResponse(Promotion p, Summary summary) {
        return new PromotionResponse(
            p.getId(),
            p.getPromoType().toJson(),
            p.getDiscountMode().toJson(),
            p.getDiscountValue(),
            p.getMaxDiscount(),
            p.getMinOrderValue(),
            p.getStartsAt(),
            p.getEndsAt(),
            p.getAppliedShopIds(),
            p.getStatus().toJson(),
            p.getCreatedAt(),
            p.getUsageLimit(),
            p.getPlatformVoucherCost() == null ? 0L : p.getPlatformVoucherCost(),
            summary.skuCount(),
            summary.lossSkuCount(),
            summary.lowSkuCount());
    }

    private record Scenario(PromoType type, DiscountMode mode, BigDecimal value, Long maxDiscount, Long minOrder,
                            Integer usageLimit, long platformCost, Instant startsAt, Instant endsAt, UUID shopId,
                            BigDecimal target, UUID excludeId, boolean draft) {
    }

    private record Catalog(List<ProductResponse> products, Map<String, Long> shipping) {
    }

    private record Line(ProductResponse product, int units, long orderValue, long discount, long shipping) {

        PricingRequest request(long priceReduction, long voucher, long platformCost, Scenario scenario) {
            return new PricingRequest(scenario.shopId(), Math.max(1, orderValue - priceReduction),
                product.costOfGoods() * units, shipping, platformCost, voucher, null, null, null, null);
        }
    }

    private record Summary(Integer skuCount, Integer lossSkuCount, Integer lowSkuCount) {

        static final Summary EMPTY = new Summary(null, null, null);
    }
}
