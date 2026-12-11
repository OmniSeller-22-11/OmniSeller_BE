package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ads.dto.request.AdSimulationRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignStatsResponse;
import omniseller.omniseller_be.ads.dto.response.AdEconomicsResponse;
import omniseller.omniseller_be.ads.dto.response.AdWindowStats;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.ai.config.AiGuardrails;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.dto.context.AiFinding;
import omniseller.omniseller_be.ai.dto.context.AiRuleHit;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.request.AiListingInputs;
import omniseller.omniseller_be.ai.dto.request.AiPriceInputs;
import omniseller.omniseller_be.ai.dto.request.AiReportInputs;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.enums.AiTemplate;
import omniseller.omniseller_be.ai.service.AiContextAssembler;
import omniseller.omniseller_be.ai.support.VietnameseNumbers;
import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.common.dto.ContentRulePackInfo;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.exception.FeatureNotAvailableException;
import omniseller.omniseller_be.common.service.ContentRuleScanner;
import omniseller.omniseller_be.order.config.ReportProperties;
import omniseller.omniseller_be.order.dto.response.ReportAnomaly;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportChannelSlice;
import omniseller.omniseller_be.order.dto.response.ReportDailyPoint;
import omniseller.omniseller_be.order.dto.response.ReportSkuSlice;
import omniseller.omniseller_be.order.dto.response.ShopOrderStatsResponse;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.request.ListingDraftRequest;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;
import omniseller.omniseller_be.product.dto.response.ListingCheckResponse;
import omniseller.omniseller_be.product.dto.response.ListingCriterion;
import omniseller.omniseller_be.product.dto.response.ListingIssue;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.listing.ListingRules;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.ListingCheckService;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.promotion.dto.response.PromotionCheck;
import omniseller.omniseller_be.promotion.dto.response.PromotionSimulationResponse;
import omniseller.omniseller_be.promotion.service.PromotionService;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.service.ShopService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class AiContextAssemblerImpl implements AiContextAssembler {

    private static final String VND = "VND";
    private static final String PERCENT = "%";
    private static final String TIMES = "x";
    private static final String DAYS = "ngày";
    private static final String ORDERS = "đơn";
    private static final String CHARACTERS = "ký tự";
    private static final String UNITS = "cái";
    private static final String SOURCE_PRODUCT = "product";
    private static final String SOURCE_CALCULATOR = "profit_calculator";
    private static final String SOURCE_ORDERS = "orders";
    private static final String SOURCE_TEXT = "selected_text";
    private static final String SOURCE_RULES = "guardrails";
    private static final String SOURCE_ADS = "ads_report";
    private static final String SOURCE_PROMOTION = "promotion_simulation";
    private static final String SOURCE_LISTING = "listing_rules";
    private static final String SOURCE_CONTENT = "content_rule_pack";
    private static final String POINTS = "điểm";
    static final String LISTING_SCORE = "listing.score_total";
    static final String LISTING_TITLE_LENGTH = "listing.title_length";
    static final String LISTING_TITLE_MAX = "listing.title_max";
    static final String TITLE_LIMIT = "text.title_limit";
    private static final String PERCENT_MODE = "percent";
    private static final String GOOD_IMPACT = "good";
    private static final String UNITS_SKU = "SKU";
    private static final int MAX_WORST_SKUS = 5;
    static final String PROMOTION_DISCOUNT_VALUE = "promotion.discount_value";
    static final String PROMOTION_MAX_DISCOUNT = "promotion.max_discount";
    static final String PROMO_DISCOUNT_VALUE = "promo.discount_value";
    static final String PROMO_MAX_DISCOUNT = "promo.max_discount";
    static final String PROMO_SKU_COUNT = "promo.sku_count";
    static final String PROMO_LOSS_COUNT = "promo.loss_sku_count";
    static final String PROMO_LOW_COUNT = "promo.low_sku_count";
    static final String PROMO_WORST_PROFIT = "promo.worst_profit_after";
    static final String PROMO_SAFE_VALUE = "promo.safe_discount_value";
    static final String PROMO_SAFE_CAP = "promo.safe_max_discount";
    private static final String SOURCE_SIMULATION = "ads_simulation";
    static final String CAMPAIGN_TARGET_ROAS = "campaign.target_roas";
    static final String CAMPAIGN_DAILY_BUDGET = "campaign.daily_budget";
    static final String ADS_DAILY_BUDGET = "ads.daily_budget";
    static final String ADS_BUDGET_DOWN = "ads.budget_scale_down";
    static final String ADS_BUDGET_UP = "ads.budget_scale_up";
    static final String ADS_PROJECTED_PROFIT = "ads.projected_daily_profit";
    static final String ADS_PROJECTED_PROFIT_DOWN = "ads.projected_daily_profit_scale_down";
    static final String ADS_PROJECTED_PROFIT_UP = "ads.projected_daily_profit_scale_up";
    static final String ADS_PROJECTED_PROFIT_TARGET = "ads.projected_daily_profit_at_target_roas";
    static final String BREAKEVEN_ROAS = "pricing.breakeven_roas";
    static final String TARGET_ROAS = "pricing.target_roas";
    private static final int PERCENT_SCALE = 2;
    private static final int DESCRIPTION_EXCERPT = 1_500;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final String INVALID_TEMPLATE = "Loại tác vụ AI không hợp lệ";
    private static final String NOTE_PRODUCT_LOCKED = "Gói hiện tại chưa mở dữ liệu sản phẩm";
    private static final String NOTE_PRICING_LOCKED = "Gói hiện tại chưa mở máy tính lãi";
    private static final String NOTE_MISSING_COST = "Chưa có giá vốn nên chưa tính được lãi";
    private static final String NOTE_LISTING_DRAFT = "Tiêu đề, mô tả, danh mục hoặc từ khoá là bản nháp trên màn hình, chưa lưu";
    private static final String NOTE_TRIAL_INPUTS = "Giá, giá vốn hoặc chi phí đang là số người bán nhập thử trên màn hình, chưa lưu";
    private static final String NOTE_PROMOTION_LOCKED = "Gói hiện tại chưa mở khuyến mãi";
    private static final String NOTE_ADS_LOCKED = "Gói hiện tại chưa mở dữ liệu quảng cáo";
    private static final String NOTE_ADS_NO_DATA = "Chưa có số liệu quảng cáo của chiến dịch, hãy nhập báo cáo quảng cáo";
    private static final String NOTE_ADS_STALE = "Số liệu quảng cáo cập nhật cách đây %d ngày";
    private static final String NOTE_MISSING_SHOP = "Chưa chọn gian hàng nên chưa áp bảng phí";
    private static final String NOTE_MISSING_FEES = "Bảng phí còn thiếu: %s";
    private static final String NOTE_SHORT_HISTORY = "Dữ liệu đơn mới có %d ngày, dưới %d ngày";
    private static final String CRITICAL = "critical";
    private static final String WARNING = "warning";
    private static final String INFO = "info";
    private static final String FLOOR_RISKY = "risky";
    private static final String FLOOR_NEEDS_IMPROVEMENT = "needs_improvement";
    private static final String SOURCE_REPORT = "order_report";
    private static final String NOTE_REPORT_LOCKED = "Gói hiện tại chưa mở báo cáo";
    private static final String NOTE_REPORT_EMPTY = "Kỳ này chưa có đơn nào";
    private static final String NOTE_REPORT_NO_PREVIOUS = "Kỳ trước chưa có đơn nên chưa so sánh được";
    static final String REPORT_GMV = "report.gmv";
    static final String REPORT_ORDERS = "report.orders";
    static final String REPORT_AOV = "report.aov";
    static final String METRIC_DAY = "day";
    private static final Set<String> REPORT_METRICS = Set.of("gmv", "orders", "aov", "profit", METRIC_DAY);
    private static final String SKU_UNIT = "SKU";
    private static final String NOTE_REPORT_NO_COST = "Chưa có giá vốn của sản phẩm nên chưa tính được lãi";
    private static final String NOTE_REPORT_MISSING_FEES = "Bảng phí sàn còn thiếu: ";
    private static final String METRIC_GMV = "gmv";
    private static final String DROP = "drop";
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("d/M");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d/M/yyyy");
    private static final Map<String, String> CHANNEL_LABELS = Map.of("shopee", "Shopee", "tiktok_shop", "TikTok Shop",
        "website", "Website", "lazada", "Lazada");
    private static final String OTHER_CHANNEL = "Kênh khác";
    private static final Set<AiTemplate> PRICE_TEMPLATES =
        Set.of(AiTemplate.PRICE_ADVICE, AiTemplate.ADS_ADVICE, AiTemplate.PROMO_CHECK);

    private final ProductService productService;
    private final PricingService pricingService;
    private final CostProfileService costProfileService;
    private final ShopService shopService;
    private final OrderService orderService;
    private final AdCampaignService adCampaignService;
    private final PromotionService promotionService;
    private final ListingCheckService listingCheckService;
    private final ContentRuleScanner contentRuleScanner;
    private final ReportProperties reportProperties;
    private final AiGuardrails guardrails;
    private final AiProperties.Context settings;

    public AiContextAssemblerImpl(ProductService productService,
                                  PricingService pricingService,
                                  CostProfileService costProfileService,
                                  ShopService shopService,
                                  OrderService orderService,
                                  AdCampaignService adCampaignService,
                                  PromotionService promotionService,
                                  ListingCheckService listingCheckService,
                                  ContentRuleScanner contentRuleScanner,
                                  AiGuardrails guardrails,
                                  AiProperties properties,
                                  ReportProperties reportProperties) {
        this.productService = productService;
        this.pricingService = pricingService;
        this.costProfileService = costProfileService;
        this.shopService = shopService;
        this.orderService = orderService;
        this.adCampaignService = adCampaignService;
        this.promotionService = promotionService;
        this.listingCheckService = listingCheckService;
        this.contentRuleScanner = contentRuleScanner;
        this.guardrails = guardrails;
        this.settings = properties.context();
        this.reportProperties = reportProperties;
    }

    @Override
    public AiContext assemble(UUID workspaceId, AiInteractionRequest request) {
        AiTemplate template = resolveTemplate(request.template());
        Builder builder = new Builder(template);
        builder.patchFields.add(AiFallbackAnswerFactoryImpl.SELECTED_TEXT);

        AdCampaignStatsResponse campaign = request.campaignId() == null ? null
            : loadCampaign(workspaceId, request.campaignId(), builder);
        UUID productId = request.productId() != null ? request.productId()
            : campaign == null ? null : campaign.productId();
        UUID shopId = request.shopId() != null ? request.shopId() : campaign == null ? null : campaign.shopId();
        ProductResponse product = productId == null ? null
            : withListing(withInputs(loadProduct(workspaceId, productId, builder), request.priceInputs(), builder),
                request.listingInputs(), builder);
        ShopPricingProfile shop = shopId == null ? null : shopService.getPricingProfile(workspaceId, shopId);
        if (product != null) {
            addProduct(product, builder);
        }
        ShopOrderStatsResponse stats = null;
        if (shop != null) {
            builder.objects.put("shop", shopObject(shop));
            stats = orderService.getShopOrderStats(workspaceId, shop.shopId(), settings.orderWindowDays());
            addOrderStats(stats, builder);
        }
        if (product != null && product.costOfGoods() != null && product.price() != null && product.price() > 0) {
            if (shop == null) {
                builder.notes.add(NOTE_MISSING_SHOP);
                builder.finding("shop.missing", WARNING, NOTE_MISSING_SHOP, true, FLOOR_NEEDS_IMPROVEMENT);
            } else {
                addPricing(workspaceId, product, shop, stats, request.priceInputs(), campaign, builder);
            }
        }
        if (campaign != null) {
            addCampaign(workspaceId, campaign, builder);
        }
        if (product != null && template == AiTemplate.LISTING_CHECK) {
            addListing(product, shop, builder);
        }
        if (request.promotionId() != null) {
            addPromotion(workspaceId, request.promotionId(), request.shopId(), productId, builder);
        }
        if (template == AiTemplate.REPORT_EXPLAIN || request.reportInputs() != null) {
            addReport(workspaceId, request.reportInputs(), shopId, builder);
        }
        if (product == null && shop == null) {
            builder.lower(AiConfidence.MEDIUM);
        }
        String selected = request.selectedText();
        builder.fact("text.selected_length", "Độ dài đoạn bôi đen", BigDecimal.valueOf(selected.length()), CHARACTERS,
            SOURCE_TEXT);
        builder.fact(TITLE_LIMIT, "Giới hạn độ dài tiêu đề", BigDecimal.valueOf(titleLimit(shop)), CHARACTERS,
            SOURCE_RULES);
        List<ContentRuleHit> hits = contentRuleScanner.scan(selected, shop == null ? null : shop.channel().toJson());
        List<AiRuleHit> ruleHits = hits.stream()
            .map(hit -> new AiRuleHit(hit.code(), hit.matched(), hit.severity(), hit.scope(), hit.source(),
                hit.replacement()))
            .toList();
        addContentRules(hits, shop == null ? null : shop.channel().toJson(), builder);
        return new AiContext(
            template.toJson(),
            blankToNull(request.screen()),
            blankToNull(request.contextLabel()),
            selected,
            request.userQuestion(),
            builder.objects,
            List.copyOf(builder.facts),
            ruleHits,
            List.copyOf(builder.findings),
            List.copyOf(builder.patchFields),
            builder.ceiling.toJson(),
            List.copyOf(builder.notes));
    }

    private int titleLimit(ShopPricingProfile shop) {
        int channelLimit = shop == null ? 0 : listingCheckService.titleMax(shop.channel().toJson());
        return channelLimit > 0 ? channelLimit : guardrails.titleMaxLength();
    }

    private AiTemplate resolveTemplate(String value) {
        if (value == null || value.isBlank()) {
            return AiTemplate.GENERAL_QA;
        }
        return AiTemplate.fromJson(value).orElseThrow(() -> new BadRequestException(INVALID_TEMPLATE));
    }

    private ProductResponse loadProduct(UUID workspaceId, UUID productId, Builder builder) {
        try {
            return productService.getProduct(workspaceId, productId);
        } catch (FeatureNotAvailableException | FeatureLockedException e) {
            builder.notes.add(NOTE_PRODUCT_LOCKED);
            builder.lower(AiConfidence.LOW);
            return null;
        }
    }

    private static ProductResponse withInputs(ProductResponse product, AiPriceInputs inputs, Builder builder) {
        if (product == null || inputs == null) {
            return product;
        }
        builder.notes.add(NOTE_TRIAL_INPUTS);
        return new ProductResponse(product.id(), product.sku(), product.name(), product.description(),
            product.categoryPath(), product.brand(), product.images(), product.tags(),
            inputs.price() == null ? product.price() : inputs.price(), product.originalPrice(),
            inputs.costOfGoods() == null ? product.costOfGoods() : inputs.costOfGoods(), product.stock(),
            product.stockStatus(), product.status(), product.createdAt(), product.updatedAt(), product.leadTimeDays());
    }

    private static ProductResponse withListing(ProductResponse product, AiListingInputs inputs, Builder builder) {
        if (product == null || inputs == null) {
            return product;
        }
        builder.notes.add(NOTE_LISTING_DRAFT);
        return new ProductResponse(product.id(), product.sku(),
            inputs.name() == null ? product.name() : inputs.name(),
            inputs.description() == null ? product.description() : inputs.description(),
            inputs.categoryPath() == null ? product.categoryPath() : inputs.categoryPath(), product.brand(),
            inputs.images() == null ? product.images() : inputs.images(),
            inputs.tags() == null ? product.tags() : inputs.tags(), product.price(), product.originalPrice(),
            product.costOfGoods(), product.stock(), product.stockStatus(), product.status(), product.createdAt(),
            product.updatedAt(), product.leadTimeDays());
    }

    private void addProduct(ProductResponse product, Builder builder) {
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("sku", product.sku());
        object.put("name", product.name());
        object.put("category_path", product.categoryPath());
        object.put("brand", product.brand());
        object.put("description_excerpt", excerpt(product.description()));
        builder.objects.put("product", object);
        builder.patchFields.add("product.name");
        builder.patchFields.add("product.description");
        builder.patchFields.add(AiFallbackAnswerFactoryImpl.PRODUCT_PRICE);
        if (product.price() != null) {
            builder.fact(AiFallbackAnswerFactoryImpl.PRODUCT_PRICE, "Giá bán", BigDecimal.valueOf(product.price()), VND,
                SOURCE_PRODUCT);
        }
        if (product.costOfGoods() != null) {
            builder.fact("product.cost_of_goods", "Giá vốn", BigDecimal.valueOf(product.costOfGoods()), VND,
                SOURCE_PRODUCT);
        } else {
            builder.notes.add(NOTE_MISSING_COST);
            builder.finding("cost.missing", WARNING, NOTE_MISSING_COST, true, FLOOR_NEEDS_IMPROVEMENT);
            builder.lower(AiConfidence.LOW);
        }
        if (product.stock() != null) {
            builder.fact("product.stock", "Tồn kho", BigDecimal.valueOf(product.stock()), UNITS, SOURCE_PRODUCT);
        }
        if (product.leadTimeDays() != null) {
            builder.fact("product.lead_time_days", "Thời gian nhập hàng", BigDecimal.valueOf(product.leadTimeDays()),
                DAYS, SOURCE_PRODUCT);
        }
        if (product.name() != null) {
            builder.fact("product.name_length", "Độ dài tên sản phẩm", BigDecimal.valueOf(product.name().length()),
                CHARACTERS, SOURCE_PRODUCT);
        }
        builder.fact("product.image_count", "Số ảnh", BigDecimal.valueOf(product.images() == null ? 0 : product.images().size()),
            "ảnh", SOURCE_PRODUCT);
    }

    private void addOrderStats(ShopOrderStatsResponse stats, Builder builder) {
        builder.fact("orders.window_days", "Số ngày xét", BigDecimal.valueOf(stats.windowDays()), DAYS, SOURCE_ORDERS);
        builder.fact("orders.count", "Số đơn trong kỳ", BigDecimal.valueOf(stats.orders()), ORDERS, SOURCE_ORDERS);
        builder.fact("orders.gmv", "Doanh thu không tính đơn huỷ", BigDecimal.valueOf(stats.gmv()), VND, SOURCE_ORDERS);
        builder.fact("orders.data_span_days", "Số ngày có dữ liệu", BigDecimal.valueOf(stats.dataSpanDays()), DAYS,
            SOURCE_ORDERS);
        if (stats.orders() > 0) {
            builder.fact("orders.cancelled_rate_pct", "Tỷ lệ huỷ",
                ratio(stats.cancelledOrders(), stats.orders()), PERCENT, SOURCE_ORDERS);
        }
        deliveredRate(stats).ifPresent(rate ->
            builder.fact("orders.delivered_rate_pct", "Tỷ lệ giao thành công", rate, PERCENT, SOURCE_ORDERS));
        if (stats.dataSpanDays() < settings.minDataDays()) {
            builder.notes.add(NOTE_SHORT_HISTORY.formatted(stats.dataSpanDays(), settings.minDataDays()));
            builder.finding("history.short", INFO, "Dữ liệu đơn chưa đủ số ngày tối thiểu để kết luận", false, null);
            builder.lower(AiConfidence.LOW);
        }
    }

    private void addPricing(UUID workspaceId, ProductResponse product, ShopPricingProfile shop,
                            ShopOrderStatsResponse stats, AiPriceInputs inputs, AdCampaignStatsResponse campaign,
                            Builder builder) {
        Optional<CostProfileResponse> costProfile = loadCostProfile(workspaceId, product.id(), shop.shopId(), builder);
        if (costProfile.isEmpty() && builder.pricingLocked) {
            return;
        }
        Long shipping = inputs != null && inputs.shippingCost() != null ? inputs.shippingCost()
            : costProfile.map(CostProfileResponse::shippingCost).orElse(null);
        Long adCost = inputs != null && inputs.adCostPerOrder() != null ? inputs.adCostPerOrder()
            : campaignAdCostPerOrder(campaign).orElseGet(() -> costProfile.map(CostProfileResponse::adCostPerOrder)
                .orElse(null));
        BigDecimal delivered = stats == null ? null : deliveredRate(stats).orElse(null);
        BigDecimal target = inputs != null && inputs.targetMarginPct() != null ? inputs.targetMarginPct()
            : settings.targetMarginPct();
        builder.targetMarginPct = target;
        PricingResponse pricing = pricingService.calculate(workspaceId,
            pricingRequest(shop.shopId(), product.price(), product.costOfGoods(), shipping, adCost, delivered, target));
        ProfitBreakdown breakdown = pricing.breakdown();
        builder.fact("pricing.total_fees", "Tổng phí sàn và thuế mỗi đơn", BigDecimal.valueOf(breakdown.totalFees()), VND,
            SOURCE_CALCULATOR);
        builder.fact(AiFallbackAnswerFactoryImpl.CONTRIBUTION_MARGIN, "Lãi mỗi đơn trước quảng cáo",
            BigDecimal.valueOf(breakdown.contributionMargin()), VND, SOURCE_CALCULATOR);
        builder.fact("pricing.contribution_margin_pct", "Biên lãi trước quảng cáo",
            scale(breakdown.contributionMarginPct()), PERCENT, SOURCE_CALCULATOR);
        if (breakdown.adCostPerOrder() > 0) {
            builder.fact("pricing.ad_cost_per_order", "Chi phí quảng cáo mỗi đơn",
                BigDecimal.valueOf(breakdown.adCostPerOrder()), VND, SOURCE_CALCULATOR);
        }
        builder.fact("pricing.profit_after_ads", "Lãi mỗi đơn sau quảng cáo",
            BigDecimal.valueOf(breakdown.profitAfterAds()), VND, SOURCE_CALCULATOR);
        builder.fact(AiFallbackAnswerFactoryImpl.PROFIT_AFTER_ADS_PCT, "Biên lãi sau quảng cáo",
            scale(breakdown.profitAfterAdsPct()), PERCENT, SOURCE_CALCULATOR);
        if (breakdown.breakevenRoas() != null) {
            builder.fact("pricing.breakeven_roas", "ROAS hoà vốn", scale(breakdown.breakevenRoas()), TIMES,
                SOURCE_CALCULATOR);
        }
        if (pricing.breakevenPrice() != null) {
            builder.fact("pricing.breakeven_price", "Giá hoà vốn", BigDecimal.valueOf(pricing.breakevenPrice()), VND,
                SOURCE_CALCULATOR);
            builder.fact("pricing.price_headroom", "Chênh lệch giá bán so với giá hoà vốn",
                BigDecimal.valueOf(product.price() - pricing.breakevenPrice()), VND, SOURCE_CALCULATOR);
        }
        builder.fact(AiFallbackAnswerFactoryImpl.TARGET_MARGIN_PCT, "Biên lãi mục tiêu",
            scale(target), PERCENT, SOURCE_CALCULATOR);
        if (pricing.targetRoas() != null) {
            builder.fact("pricing.target_roas", "ROAS mục tiêu", scale(pricing.targetRoas()), TIMES, SOURCE_CALCULATOR);
        }
        if (pricing.priceForTargetMargin() != null) {
            builder.fact(AiFallbackAnswerFactoryImpl.PRICE_FOR_TARGET, "Giá để đạt biên mục tiêu",
                BigDecimal.valueOf(pricing.priceForTargetMargin()), VND, SOURCE_CALCULATOR);
            PricingResponse atTarget = pricingService.calculate(workspaceId, pricingRequest(shop.shopId(),
                pricing.priceForTargetMargin(), product.costOfGoods(), shipping, adCost, delivered, target));
            builder.fact(AiFallbackAnswerFactoryImpl.PROFIT_GAIN_AT_TARGET, "Lãi thêm mỗi đơn nếu đổi sang giá mục tiêu",
                BigDecimal.valueOf(atTarget.breakdown().profitAfterAds() - breakdown.profitAfterAds()), VND,
                SOURCE_CALCULATOR);
            builder.fact(AiFallbackAnswerFactoryImpl.MARGIN_AT_TARGET, "Biên lãi sau quảng cáo ở giá mục tiêu",
                scale(atTarget.breakdown().profitAfterAdsPct()), PERCENT, SOURCE_CALCULATOR);
        }
        addPriceFindings(breakdown, target, campaign != null && builder.template == AiTemplate.ADS_ADVICE, builder);
        if (!pricing.missingFeeTypes().isEmpty()) {
            String missing = NOTE_MISSING_FEES.formatted(pricing.missingFeeTypes().stream()
                .map(type -> type.toJson())
                .toList());
            builder.notes.add(missing);
            builder.finding("fees.missing", WARNING, missing, false, null);
            builder.lower(AiConfidence.LOW);
        }
    }

    private void addPriceFindings(ProfitBreakdown breakdown, BigDecimal target, boolean campaignJudgesAds,
                                  Builder builder) {
        if (breakdown.contributionMargin() <= 0) {
            builder.finding("price.below_breakeven", CRITICAL,
                "Giá bán chưa bù đủ giá vốn, phí sàn, thuế và vận chuyển", true, FLOOR_RISKY);
        } else if (campaignJudgesAds) {
            return;
        } else if (breakdown.profitAfterAds() < 0) {
            builder.finding("price.loss_after_ads", CRITICAL,
                "Có lãi trước quảng cáo nhưng chi phí quảng cáo mỗi đơn làm lỗ", true, FLOOR_RISKY);
        } else if (breakdown.profitAfterAdsPct() != null
            && breakdown.profitAfterAdsPct().compareTo(target) < 0) {
            builder.finding("price.margin_below_target", WARNING,
                "Biên lãi sau quảng cáo thấp hơn biên mục tiêu", true, FLOOR_NEEDS_IMPROVEMENT);
        }
    }

    private AdCampaignStatsResponse loadCampaign(UUID workspaceId, UUID campaignId, Builder builder) {
        try {
            return adCampaignService.getStats(workspaceId, campaignId);
        } catch (FeatureNotAvailableException | FeatureLockedException e) {
            builder.notes.add(NOTE_ADS_LOCKED);
            builder.lower(AiConfidence.LOW);
            return null;
        }
    }

    private static Optional<Long> campaignAdCostPerOrder(AdCampaignStatsResponse campaign) {
        if (campaign == null || campaign.shortWindow().orders() <= 0) {
            return Optional.empty();
        }
        AdWindowStats window = campaign.shortWindow();
        return Optional.of(BigDecimal.valueOf(window.spend())
            .divide(BigDecimal.valueOf(window.orders()), 0, RoundingMode.HALF_UP).longValue());
    }

    private void addCampaign(UUID workspaceId, AdCampaignStatsResponse campaign, Builder builder) {
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("name", campaign.name());
        object.put("channel_ad_type", campaign.channelAdType());
        object.put("as_of", campaign.asOf() == null ? null : campaign.asOf().toString());
        builder.objects.put("campaign", object);
        builder.patchFields.add(CAMPAIGN_TARGET_ROAS);
        builder.patchFields.add(CAMPAIGN_DAILY_BUDGET);
        builder.fact(ADS_DAILY_BUDGET, "Ngân sách mỗi ngày", BigDecimal.valueOf(campaign.dailyBudget()), VND, SOURCE_ADS);
        addWindow(campaign.shortWindow(), "short_window", builder);
        addWindow(campaign.longWindow(), "long_window", builder);
        if (campaign.lastDataDaysAgo() != null) {
            builder.fact("ads.last_data_days_ago", "Số ngày từ lần cập nhật số liệu quảng cáo gần nhất",
                BigDecimal.valueOf(campaign.lastDataDaysAgo()), DAYS, SOURCE_ADS);
        }
        if (campaign.longWindow().daysWithData() == 0) {
            builder.notes.add(NOTE_ADS_NO_DATA);
            builder.finding("ads.no_data", WARNING, NOTE_ADS_NO_DATA, true, FLOOR_NEEDS_IMPROVEMENT);
            builder.lower(AiConfidence.LOW);
            return;
        }
        if (campaign.stale()) {
            builder.notes.add(NOTE_ADS_STALE.formatted(campaign.lastDataDaysAgo()));
            builder.finding("ads.stale_data", WARNING, NOTE_ADS_STALE.formatted(campaign.lastDataDaysAgo()), true, null);
            builder.lower(AiConfidence.MEDIUM);
        }
        BigDecimal roas = campaign.shortWindow().roas();
        Optional<BigDecimal> breakeven = builder.value(BREAKEVEN_ROAS);
        Optional<BigDecimal> targetRoas = builder.value(TARGET_ROAS);
        if (roas != null && breakeven.isPresent() && roas.compareTo(breakeven.get()) < 0) {
            builder.finding("ads.below_breakeven", CRITICAL,
                "ROAS %d ngày gần nhất thấp hơn ROAS hoà vốn, mỗi đồng quảng cáo đang làm lỗ"
                    .formatted(campaign.shortWindow().windowDays()), true, FLOOR_RISKY);
        } else if (roas != null && targetRoas.isPresent() && roas.compareTo(targetRoas.get()) < 0) {
            builder.finding("ads.below_target", WARNING,
                "ROAS %d ngày gần nhất có lãi nhưng chưa đạt ROAS mục tiêu".formatted(campaign.shortWindow().windowDays()),
                true, FLOOR_NEEDS_IMPROVEMENT);
        } else if (roas != null && breakeven.isPresent() && targetRoas.isEmpty()) {
            builder.finding("ads.target_unreachable", WARNING,
                "Biên lãi trước quảng cáo không đủ để đạt biên mục tiêu ở bất kỳ ROAS nào", true,
                FLOOR_NEEDS_IMPROVEMENT);
        }
        builder.fact(ADS_BUDGET_DOWN, "Ngân sách nếu giảm một bước", BigDecimal.valueOf(campaign.budgetScaleDown()),
            VND, SOURCE_ADS);
        builder.fact(ADS_BUDGET_UP, "Ngân sách nếu tăng một bước", BigDecimal.valueOf(campaign.budgetScaleUp()), VND,
            SOURCE_ADS);
        if (roas != null) {
            simulate(workspaceId, campaign, campaign.dailyBudget(), roas, builder).ifPresent(profit ->
                builder.fact(ADS_PROJECTED_PROFIT, "Lãi dự kiến mỗi ngày nếu giữ ngân sách và ROAS hiện tại",
                    BigDecimal.valueOf(profit), VND, SOURCE_SIMULATION));
            simulate(workspaceId, campaign, campaign.budgetScaleDown(), roas, builder).ifPresent(profit ->
                builder.fact(ADS_PROJECTED_PROFIT_DOWN, "Lãi dự kiến mỗi ngày nếu giảm ngân sách, giả định ROAS không đổi",
                    BigDecimal.valueOf(profit), VND, SOURCE_SIMULATION));
            simulate(workspaceId, campaign, campaign.budgetScaleUp(), roas, builder).ifPresent(profit ->
                builder.fact(ADS_PROJECTED_PROFIT_UP, "Lãi dự kiến mỗi ngày nếu tăng ngân sách, giả định ROAS không đổi",
                    BigDecimal.valueOf(profit), VND, SOURCE_SIMULATION));
        }
        targetRoas.flatMap(value -> simulate(workspaceId, campaign, campaign.dailyBudget(), value, builder))
            .ifPresent(profit -> builder.fact(ADS_PROJECTED_PROFIT_TARGET,
                "Lãi dự kiến mỗi ngày nếu đạt ROAS mục tiêu với ngân sách hiện tại", BigDecimal.valueOf(profit), VND,
                SOURCE_SIMULATION));
    }

    private void addWindow(AdWindowStats window, String suffix, Builder builder) {
        String days = window.windowDays() + " ngày gần nhất";
        builder.fact("ads.window_days_" + suffix, "Số ngày của kỳ", BigDecimal.valueOf(window.windowDays()), DAYS,
            SOURCE_ADS);
        builder.fact("ads.days_with_data_" + suffix, "Số ngày có số liệu trong " + days,
            BigDecimal.valueOf(window.daysWithData()), DAYS, SOURCE_ADS);
        builder.fact("ads.spend_" + suffix, "Chi phí quảng cáo " + days, BigDecimal.valueOf(window.spend()), VND,
            SOURCE_ADS);
        builder.fact("ads.gmv_" + suffix, "Doanh thu từ quảng cáo " + days, BigDecimal.valueOf(window.gmv()), VND,
            SOURCE_ADS);
        builder.fact("ads.orders_" + suffix, "Số đơn từ quảng cáo " + days, BigDecimal.valueOf(window.orders()), ORDERS,
            SOURCE_ADS);
        if (window.roas() != null) {
            builder.fact("ads.roas_" + suffix, "ROAS " + days, window.roas(), TIMES, SOURCE_ADS);
        }
    }

    private Optional<Long> simulate(UUID workspaceId, AdCampaignStatsResponse campaign, long budget, BigDecimal roas,
                                    Builder builder) {
        try {
            AdEconomicsResponse economics = adCampaignService.simulate(workspaceId, new AdSimulationRequest(
                campaign.productId(), campaign.shopId(), budget, roas, builder.targetMarginPct));
            return Optional.ofNullable(economics.expectedDailyProfit());
        } catch (BadRequestException | FeatureNotAvailableException | FeatureLockedException e) {
            return Optional.empty();
        }
    }

    private void addContentRules(List<ContentRuleHit> hits, String channel, Builder builder) {
        ContentRulePackInfo pack = contentRuleScanner.info();
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("version", pack.version());
        object.put("effective_from", pack.effectiveFrom().toString());
        object.put("hits", hits.stream().map(hit -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", hit.code());
            item.put("matched", hit.matched());
            item.put("severity", hit.severity());
            item.put("scope", hit.scope());
            item.put("source", hit.source());
            item.put("reason", hit.reason());
            item.put("replacement", hit.replacement());
            return item;
        }).toList());
        if (builder.template == AiTemplate.CONTENT_CHECK) {
            object.put("catalog", contentRuleScanner.catalog(channel).stream().map(rule -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("code", rule.code());
                item.put("scope", rule.scope());
                item.put("severity", rule.severity());
                item.put("label", rule.label());
                item.put("source", rule.source());
                return item;
            }).toList());
        }
        builder.objects.put("content_rules", object);
        builder.fact("content.hit_count", "Số vi phạm nội dung", BigDecimal.valueOf(hits.size()), "lỗi", SOURCE_CONTENT);
        builder.fact("content.critical_count", "Số vi phạm nghiêm trọng",
            BigDecimal.valueOf(hits.stream().filter(hit -> CRITICAL.equals(hit.severity())).count()), "lỗi",
            SOURCE_CONTENT);
        hits.stream().map(ContentRuleHit::code).distinct().forEach(code -> {
            ContentRuleHit hit = hits.stream().filter(item -> item.code().equals(code)).findFirst().orElseThrow();
            String floor = switch (hit.severity()) {
                case CRITICAL -> FLOOR_RISKY;
                case WARNING -> FLOOR_NEEDS_IMPROVEMENT;
                default -> null;
            };
            builder.finding("content." + code, hit.severity(),
                "Cụm \"%s\" vi phạm: %s (%s)".formatted(hit.matched(), hit.reason(), hit.source()), false, floor);
        });
    }

    private void addReport(UUID workspaceId, AiReportInputs inputs, UUID shopId, Builder builder) {
        ReportBreakdownResponse report;
        try {
            report = orderService.getReportBreakdown(workspaceId, inputs == null ? null : inputs.days(), shopId);
        } catch (BadRequestException e) {
            builder.notes.add(e.getMessage());
            builder.lower(AiConfidence.LOW);
            return;
        } catch (FeatureNotAvailableException | FeatureLockedException e) {
            builder.notes.add(NOTE_REPORT_LOCKED);
            builder.lower(AiConfidence.LOW);
            return;
        }
        String metric = inputs != null && inputs.metric() != null && REPORT_METRICS.contains(inputs.metric())
            ? inputs.metric() : METRIC_GMV;
        LocalDate focusDate = inputs == null ? null : inputs.date();
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("from", report.from().format(DATE_FORMAT));
        object.put("to", report.to().format(DATE_FORMAT));
        object.put("previous_from", report.previousFrom().format(DATE_FORMAT));
        object.put("previous_to", report.previousTo().format(DATE_FORMAT));
        object.put("focus", focusDate != null ? METRIC_DAY : metric);
        object.put("revenue_definition", "Doanh thu là tổng giá trị đơn không tính đơn đã huỷ");
        object.put("channels", report.channels().stream().map(channel -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("channel", channel.channel());
            item.put("label", channelLabel(channel.channel()));
            return item;
        }).toList());
        object.put("skus", report.skus().stream().map(sku -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rank", sku.rank());
            item.put("sku", sku.sku());
            item.put("name", sku.name());
            return item;
        }).toList());
        builder.objects.put("report", object);

        builder.fact("report.days", "Số ngày của kỳ", BigDecimal.valueOf(report.days()), DAYS, SOURCE_REPORT);
        builder.fact(REPORT_GMV, "Doanh thu kỳ này", BigDecimal.valueOf(report.current().gmv()), VND, SOURCE_REPORT);
        builder.fact(REPORT_ORDERS, "Số đơn kỳ này", BigDecimal.valueOf(report.current().orders()), ORDERS,
            SOURCE_REPORT);
        builder.fact(REPORT_AOV, "Giá trị đơn trung bình kỳ này", BigDecimal.valueOf(report.current().aov()), VND,
            SOURCE_REPORT);
        builder.fact("report.cancelled_orders", "Số đơn đã huỷ kỳ này",
            BigDecimal.valueOf(report.current().cancelledOrders()), ORDERS, SOURCE_REPORT);
        addReportProfit(report, builder);
        if (report.current().orders() == 0) {
            builder.notes.add(NOTE_REPORT_EMPTY);
            builder.lower(AiConfidence.LOW);
        }
        if (report.previous().orders() > 0) {
            builder.fact("report.previous_gmv", "Doanh thu kỳ trước", BigDecimal.valueOf(report.previous().gmv()), VND,
                SOURCE_REPORT);
            builder.fact("report.previous_orders", "Số đơn kỳ trước", BigDecimal.valueOf(report.previous().orders()),
                ORDERS, SOURCE_REPORT);
            builder.fact("report.previous_aov", "Giá trị đơn trung bình kỳ trước",
                BigDecimal.valueOf(report.previous().aov()), VND, SOURCE_REPORT);
            builder.fact("report.gmv_change", "Doanh thu thay đổi so với kỳ trước",
                BigDecimal.valueOf(report.change().gmvChange()), VND, SOURCE_REPORT);
            if (report.change().gmvChangePct() != null) {
                builder.fact("report.gmv_change_pct", "Doanh thu thay đổi so với kỳ trước (%)",
                    report.change().gmvChangePct(), PERCENT, SOURCE_REPORT);
            }
            builder.fact("report.orders_change", "Số đơn thay đổi so với kỳ trước",
                BigDecimal.valueOf(report.change().ordersChange()), ORDERS, SOURCE_REPORT);
            builder.fact("report.aov_change", "Giá trị đơn trung bình thay đổi so với kỳ trước",
                BigDecimal.valueOf(report.change().aovChange()), VND, SOURCE_REPORT);
            builder.fact("report.orders_effect", "Phần doanh thu thay đổi do số đơn",
                BigDecimal.valueOf(report.change().ordersEffect()), VND, SOURCE_REPORT);
            builder.fact("report.aov_effect", "Phần doanh thu thay đổi do giá trị đơn trung bình",
                BigDecimal.valueOf(report.change().aovEffect()), VND, SOURCE_REPORT);
            addReportDrop(report, builder);
        } else if (report.current().orders() > 0) {
            builder.notes.add(NOTE_REPORT_NO_PREVIOUS);
        }
        addReportChannels(report, builder);
        for (ReportSkuSlice sku : report.skus()) {
            String key = "report.sku_" + sku.rank();
            String name = sku.sku() == null ? sku.name() : sku.sku() + " " + sku.name();
            builder.fact(key + ".gmv", "Doanh thu SKU " + name, BigDecimal.valueOf(sku.gmv()), VND, SOURCE_REPORT);
            builder.fact(key + ".quantity", "Số lượng bán SKU " + name, BigDecimal.valueOf(sku.quantity()), UNITS,
                SOURCE_REPORT);
            builder.fact(key + ".share_pct", "Tỷ trọng doanh thu SKU " + name, sku.sharePct(), PERCENT, SOURCE_REPORT);
            if (report.previous().orders() > 0) {
                builder.fact(key + ".gmv_change", "Doanh thu SKU " + name + " thay đổi so với kỳ trước",
                    BigDecimal.valueOf(sku.gmvChange()), VND, SOURCE_REPORT);
            }
            if (sku.profit() != null) {
                builder.fact(key + ".profit", "Lãi sau phí SKU " + name, BigDecimal.valueOf(sku.profit()), VND,
                    SOURCE_REPORT);
                if (sku.marginPct() != null) {
                    builder.fact(key + ".margin_pct", "Biên lãi sau phí SKU " + name, sku.marginPct(), PERCENT,
                        SOURCE_REPORT);
                }
            }
        }
        if (report.remainder().otherSkuCount() > 0) {
            builder.fact("report.other_skus_gmv", "Doanh thu các SKU còn lại",
                BigDecimal.valueOf(report.remainder().otherGmv()), VND, SOURCE_REPORT);
        }
        if (report.remainder().orderAdjustment() != 0) {
            builder.fact("report.order_adjustment", "Chênh lệch giữa tổng đơn và tiền hàng (phí vận chuyển, giảm giá cấp đơn)",
                BigDecimal.valueOf(report.remainder().orderAdjustment()), VND, SOURCE_REPORT);
        }
        addReportAnomalies(report, builder);
        if (focusDate != null) {
            addReportDay(report, focusDate, builder);
        }
    }

    private void addReportProfit(ReportBreakdownResponse report, Builder builder) {
        if (!report.missingFeeTypes().isEmpty()) {
            builder.notes.add(NOTE_REPORT_MISSING_FEES + String.join(", ", report.missingFeeTypes()));
            builder.lower(AiConfidence.MEDIUM);
        }
        if (report.current().costedRevenue() == 0) {
            if (report.current().orders() > 0) {
                builder.notes.add(NOTE_REPORT_NO_COST);
            }
            return;
        }
        builder.fact("report.profit", "Lãi sau phí kỳ này (trừ giá vốn, phí sàn, thuế khấu trừ, ship người bán chịu; chưa trừ quảng cáo)",
            BigDecimal.valueOf(report.current().profit()), VND, SOURCE_REPORT);
        builder.fact("report.profit_coverage_pct", "Phần doanh thu tiền hàng có giá vốn để tính lãi",
            report.current().profitCoveragePct(), PERCENT, SOURCE_REPORT);
        if (report.previous().costedRevenue() > 0) {
            builder.fact("report.previous_profit", "Lãi sau phí kỳ trước", BigDecimal.valueOf(report.previous().profit()),
                VND, SOURCE_REPORT);
            builder.fact("report.profit_change", "Lãi sau phí thay đổi so với kỳ trước",
                BigDecimal.valueOf(report.change().profitChange()), VND, SOURCE_REPORT);
        }
        builder.fact("report.loss_sku_count", "Số SKU bán lỗ sau phí trong kỳ", BigDecimal.valueOf(report.lossSkuCount()),
            SKU_UNIT, SOURCE_REPORT);
        builder.objects.get("report").put("loss_skus", report.lossSkus().stream().map(sku -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rank", sku.rank());
            item.put("sku", sku.sku());
            item.put("name", sku.name());
            return item;
        }).toList());
        for (ReportSkuSlice sku : report.lossSkus()) {
            String name = sku.sku() == null ? sku.name() : sku.sku() + " " + sku.name();
            builder.fact("report.loss_sku_" + sku.rank() + ".profit", "Lãi sau phí SKU lỗ " + name,
                BigDecimal.valueOf(sku.profit()), VND, SOURCE_REPORT);
        }
        if (report.lossSkuCount() > 0) {
            builder.finding("report.loss_skus", WARNING, "%d SKU bán lỗ sau phí trong kỳ".formatted(report.lossSkuCount()),
                false, FLOOR_NEEDS_IMPROVEMENT);
        }
    }

    private void addReportDrop(ReportBreakdownResponse report, Builder builder) {
        BigDecimal pct = report.change().gmvChangePct();
        if (pct == null || pct.signum() >= 0) {
            return;
        }
        String message = "Doanh thu giảm %s%% so với kỳ trước".formatted(VietnameseNumbers.format(pct.abs()));
        if (pct.abs().compareTo(reportProperties.dropRiskyPct()) >= 0) {
            builder.finding("report.gmv_drop", CRITICAL, message, false, FLOOR_RISKY);
        } else if (pct.abs().compareTo(reportProperties.dropWarningPct()) >= 0) {
            builder.finding("report.gmv_drop", WARNING, message, false, FLOOR_NEEDS_IMPROVEMENT);
        }
    }

    private void addReportChannels(ReportBreakdownResponse report, Builder builder) {
        List<ReportChannelSlice> selling = report.channels().stream().filter(channel -> channel.gmv() > 0).toList();
        for (ReportChannelSlice channel : report.channels()) {
            String key = "report.channel." + channel.channel();
            String label = channelLabel(channel.channel());
            builder.fact(key + ".gmv", "Doanh thu kênh " + label, BigDecimal.valueOf(channel.gmv()), VND,
                SOURCE_REPORT);
            builder.fact(key + ".orders", "Số đơn kênh " + label, BigDecimal.valueOf(channel.orders()), ORDERS,
                SOURCE_REPORT);
            builder.fact(key + ".share_pct", "Tỷ trọng doanh thu kênh " + label, channel.sharePct(), PERCENT,
                SOURCE_REPORT);
            if (report.previous().orders() > 0) {
                builder.fact(key + ".gmv_change", "Doanh thu kênh " + label + " thay đổi so với kỳ trước",
                    BigDecimal.valueOf(channel.gmvChange()), VND, SOURCE_REPORT);
            }
            if (report.current().costedRevenue() > 0) {
                builder.fact(key + ".profit", "Lãi sau phí kênh " + label, BigDecimal.valueOf(channel.profit()), VND,
                    SOURCE_REPORT);
            }
        }
        if (selling.size() > 1 && selling.getFirst().sharePct().compareTo(reportProperties.channelConcentrationPct()) >= 0) {
            ReportChannelSlice top = selling.getFirst();
            builder.finding("report.channel_concentration", INFO, "Kênh %s chiếm %s%% doanh thu".formatted(
                channelLabel(top.channel()), VietnameseNumbers.format(top.sharePct())), false, null);
        }
    }

    private void addReportAnomalies(ReportBreakdownResponse report, Builder builder) {
        builder.fact("report.anomaly_count", "Số ngày bất thường trong kỳ", BigDecimal.valueOf(report.anomalies().size()),
            DAYS, SOURCE_REPORT);
        int index = 0;
        for (ReportAnomaly anomaly : report.anomalies()) {
            index++;
            String key = "report.anomaly_" + index;
            boolean gmv = METRIC_GMV.equals(anomaly.metric());
            String unit = gmv ? VND : ORDERS;
            String what = gmv ? "doanh thu" : "số đơn";
            String day = anomaly.date().format(DAY_FORMAT);
            builder.fact(key + ".value", "Ngày " + day + ": " + what, BigDecimal.valueOf(anomaly.value()), unit,
                SOURCE_REPORT);
            builder.fact(key + ".baseline", "Ngày " + day + ": " + what + " thường ngày",
                BigDecimal.valueOf(anomaly.baseline()), unit, SOURCE_REPORT);
            builder.fact(key + ".deviation_pct", "Ngày " + day + ": lệch so với thường ngày", anomaly.deviationPct(),
                PERCENT, SOURCE_REPORT);
            boolean drop = DROP.equals(anomaly.direction());
            String message = "Ngày %s %s %s, %s %s%% so với mức thường ngày %s".formatted(day, what,
                amount(anomaly.value(), unit), drop ? "thấp hơn" : "cao hơn",
                VietnameseNumbers.format(anomaly.deviationPct().abs()), amount(anomaly.baseline(), unit));
            builder.finding("report.anomaly." + anomaly.date(), drop ? WARNING : INFO, message, false,
                drop ? FLOOR_NEEDS_IMPROVEMENT : null);
        }
    }

    private void addReportDay(ReportBreakdownResponse report, LocalDate date, Builder builder) {
        report.daily().stream().filter(point -> point.date().equals(date)).findFirst().ifPresent(point -> {
            addDayFacts(point, builder);
            report.anomalies().stream().filter(anomaly -> anomaly.date().equals(date)).findFirst().ifPresent(anomaly -> {
                builder.fact("report.day.baseline", "Mức thường ngày của ngày được chọn",
                    BigDecimal.valueOf(anomaly.baseline()), METRIC_GMV.equals(anomaly.metric()) ? VND : ORDERS,
                    SOURCE_REPORT);
                builder.fact("report.day.deviation_pct", "Ngày được chọn lệch so với thường ngày",
                    anomaly.deviationPct(), PERCENT, SOURCE_REPORT);
            });
            builder.objects.get("report").put("day", date.format(DAY_FORMAT));
            builder.objects.get("report").put("day_iso", date.toString());
        });
    }

    private static void addDayFacts(ReportDailyPoint point, Builder builder) {
        builder.fact("report.day.gmv", "Doanh thu ngày được chọn", BigDecimal.valueOf(point.gmv()), VND, SOURCE_REPORT);
        builder.fact("report.day.orders", "Số đơn ngày được chọn", BigDecimal.valueOf(point.orders()), ORDERS,
            SOURCE_REPORT);
        builder.fact("report.day.aov", "Giá trị đơn trung bình ngày được chọn", BigDecimal.valueOf(point.aov()), VND,
            SOURCE_REPORT);
    }

    static String channelLabel(String channel) {
        return CHANNEL_LABELS.getOrDefault(channel, OTHER_CHANNEL);
    }

    private static String amount(long value, String unit) {
        String formatted = VietnameseNumbers.format(BigDecimal.valueOf(value));
        return VND.equals(unit) ? formatted + "đ" : formatted + " " + unit;
    }

    private void addListing(ProductResponse product, ShopPricingProfile shop, Builder builder) {
        ListingCheckResponse listing = listingCheckService.evaluate(new ListingDraftRequest(product.name(),
            product.description(), product.categoryPath(), product.tags(), product.images(),
            shop == null ? null : shop.channel().toJson()));
        Map<String, Object> productObject = builder.objects.get("product");
        if (productObject != null) {
            productObject.put("description", product.description());
            productObject.put("tags", product.tags());
        }
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("channel", listing.channel());
        object.put("rules_version", listing.rulesVersion());
        builder.objects.put("listing", object);
        ListingRules.ChannelLimits limits = listing.limits();
        builder.fact(LISTING_SCORE, "Điểm listing", BigDecimal.valueOf(listing.score()), POINTS, SOURCE_LISTING);
        for (ListingCriterion criterion : listing.criteria()) {
            builder.fact("listing.score_" + criterion.code(), "Điểm " + criterion.label().toLowerCase(Locale.ROOT),
                BigDecimal.valueOf(criterion.score()), POINTS, SOURCE_LISTING);
            for (ListingIssue issue : criterion.issues()) {
                String floor = switch (issue.severity()) {
                    case CRITICAL -> FLOOR_RISKY;
                    case WARNING -> FLOOR_NEEDS_IMPROVEMENT;
                    default -> null;
                };
                builder.finding(issue.code(), issue.severity(), issue.message(), false, floor);
            }
        }
        builder.fact(LISTING_TITLE_LENGTH, "Độ dài tiêu đề", BigDecimal.valueOf(listing.titleLength()), CHARACTERS,
            SOURCE_LISTING);
        builder.fact("listing.title_min", "Độ dài tiêu đề tối thiểu", BigDecimal.valueOf(limits.titleMin()),
            CHARACTERS, SOURCE_LISTING);
        builder.fact(LISTING_TITLE_MAX, "Độ dài tiêu đề tối đa", BigDecimal.valueOf(limits.titleMax()), CHARACTERS,
            SOURCE_LISTING);
        builder.fact("listing.description_length", "Độ dài mô tả", BigDecimal.valueOf(listing.descriptionLength()),
            CHARACTERS, SOURCE_LISTING);
        builder.fact("listing.description_min", "Độ dài mô tả tối thiểu", BigDecimal.valueOf(limits.descriptionMin()),
            CHARACTERS, SOURCE_LISTING);
        builder.fact("listing.description_max", "Độ dài mô tả tối đa", BigDecimal.valueOf(limits.descriptionMax()),
            CHARACTERS, SOURCE_LISTING);
        builder.fact("listing.image_count", "Số ảnh", BigDecimal.valueOf(listing.imageCount()), "ảnh", SOURCE_LISTING);
        builder.fact("listing.images_min", "Số ảnh tối thiểu", BigDecimal.valueOf(limits.imagesMin()), "ảnh",
            SOURCE_LISTING);
        builder.fact("listing.images_recommended", "Số ảnh nên có", BigDecimal.valueOf(limits.imagesRecommended()),
            "ảnh", SOURCE_LISTING);
        builder.fact("listing.tag_count", "Số từ khoá", BigDecimal.valueOf(listing.tagCount()), "từ khoá",
            SOURCE_LISTING);
        builder.fact("listing.tags_min", "Số từ khoá tối thiểu", BigDecimal.valueOf(limits.tagsMin()), "từ khoá",
            SOURCE_LISTING);
        builder.fact("listing.category_depth", "Số cấp danh mục", BigDecimal.valueOf(listing.categoryDepth()), "cấp",
            SOURCE_LISTING);
        builder.fact("listing.category_depth_min", "Số cấp danh mục nên có",
            BigDecimal.valueOf(limits.categoryDepthMin()), "cấp", SOURCE_LISTING);
    }

    private void addPromotion(UUID workspaceId, UUID promotionId, UUID shopId, UUID productId, Builder builder) {
        PromotionSimulationResponse simulation;
        try {
            simulation = promotionService.simulateSaved(workspaceId, promotionId, shopId);
        } catch (BadRequestException e) {
            builder.notes.add(e.getMessage());
            builder.lower(AiConfidence.LOW);
            return;
        } catch (FeatureNotAvailableException | FeatureLockedException e) {
            builder.notes.add(NOTE_PROMOTION_LOCKED);
            builder.lower(AiConfidence.LOW);
            return;
        }
        boolean percent = PERCENT_MODE.equals(simulation.discountMode());
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("type", simulation.promoType());
        object.put("discount_mode", simulation.discountMode());
        object.put("worst_skus", simulation.skus().stream()
            .filter(sku -> sku.profitAfter() != null && !GOOD_IMPACT.equals(sku.impact()))
            .limit(MAX_WORST_SKUS)
            .map(sku -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("sku", sku.sku());
                item.put("name", sku.name());
                item.put("impact", sku.impact());
                return item;
            })
            .toList());
        builder.objects.put("promotion", object);
        String discountUnit = percent ? PERCENT : VND;
        builder.fact(PROMO_DISCOUNT_VALUE, "Mức giảm", simulation.discountValue(), discountUnit, SOURCE_PROMOTION);
        if (simulation.maxDiscount() != null) {
            builder.fact(PROMO_MAX_DISCOUNT, "Mức giảm tối đa mỗi đơn", BigDecimal.valueOf(simulation.maxDiscount()),
                VND, SOURCE_PROMOTION);
        }
        if (simulation.minOrderValue() != null) {
            builder.fact("promo.min_order_value", "Giá trị đơn tối thiểu", BigDecimal.valueOf(simulation.minOrderValue()),
                VND, SOURCE_PROMOTION);
        }
        if (simulation.usageLimit() != null) {
            builder.fact("promo.usage_limit", "Giới hạn lượt dùng", BigDecimal.valueOf(simulation.usageLimit()),
                "lượt", SOURCE_PROMOTION);
        }
        if (simulation.platformVoucherCost() > 0) {
            builder.fact("promo.platform_voucher_cost", "Phần voucher sàn shop chịu mỗi đơn",
                BigDecimal.valueOf(simulation.platformVoucherCost()), VND, SOURCE_PROMOTION);
        }
        builder.fact("promo.target_margin_pct", "Biên lãi mục tiêu", scale(simulation.targetMarginPct()), PERCENT,
            SOURCE_PROMOTION);
        builder.fact(PROMO_SKU_COUNT, "Số SKU đã tính lãi", BigDecimal.valueOf(simulation.skuCount()), UNITS_SKU,
            SOURCE_PROMOTION);
        builder.fact(PROMO_LOSS_COUNT, "Số SKU lỗ sau khuyến mãi", BigDecimal.valueOf(simulation.lossSkuCount()),
            UNITS_SKU, SOURCE_PROMOTION);
        builder.fact(PROMO_LOW_COUNT, "Số SKU lãi dưới biên mục tiêu", BigDecimal.valueOf(simulation.lowSkuCount()),
            UNITS_SKU, SOURCE_PROMOTION);
        if (simulation.missingCostCount() > 0) {
            builder.fact("promo.missing_cost_count", "Số sản phẩm chưa có giá vốn",
                BigDecimal.valueOf(simulation.missingCostCount()), UNITS_SKU, SOURCE_PROMOTION);
        }
        if (simulation.maxDiscountPerOrder() != null) {
            builder.fact("promo.max_discount_per_order", "Số tiền giảm lớn nhất mỗi đơn",
                BigDecimal.valueOf(simulation.maxDiscountPerOrder()), VND, SOURCE_PROMOTION);
        }
        if (simulation.maxBudget() != null) {
            builder.fact("promo.max_budget", "Tổng chi khuyến mãi tối đa theo giới hạn lượt",
                BigDecimal.valueOf(simulation.maxBudget()), VND, SOURCE_PROMOTION);
        }
        simulation.skus().stream().filter(sku -> sku.profitAfter() != null).findFirst().ifPresent(worst -> {
            builder.fact(PROMO_WORST_PROFIT, "Lãi mỗi đơn thấp nhất sau khuyến mãi",
                BigDecimal.valueOf(worst.profitAfter()), VND, SOURCE_PROMOTION);
            builder.fact("promo.worst_margin_after_pct", "Biên lãi thấp nhất sau khuyến mãi",
                scale(worst.marginAfterPct()), PERCENT, SOURCE_PROMOTION);
        });
        if (simulation.safeDiscountValue() != null) {
            builder.fact(PROMO_SAFE_VALUE, "Mức giảm lớn nhất mà không SKU nào lỗ", simulation.safeDiscountValue(),
                discountUnit, SOURCE_PROMOTION);
            builder.patchFields.add(PROMOTION_DISCOUNT_VALUE);
        }
        if (simulation.safeMaxDiscount() != null) {
            builder.fact(PROMO_SAFE_CAP, "Mức giảm tối đa mỗi đơn mà không SKU nào lỗ",
                BigDecimal.valueOf(simulation.safeMaxDiscount()), VND, SOURCE_PROMOTION);
            builder.patchFields.add(PROMOTION_MAX_DISCOUNT);
        }
        if (productId != null) {
            simulation.skus().stream()
                .filter(sku -> productId.equals(sku.productId()) && sku.profitAfter() != null)
                .findFirst()
                .ifPresent(sku -> {
                    builder.fact("promo.product_discount", "Số tiền giảm của sản phẩm đang xem",
                        BigDecimal.valueOf(sku.discount()), VND, SOURCE_PROMOTION);
                    builder.fact("promo.product_profit_before", "Lãi mỗi đơn của sản phẩm trước khuyến mãi",
                        BigDecimal.valueOf(sku.profitBefore()), VND, SOURCE_PROMOTION);
                    builder.fact("promo.product_profit_after", "Lãi mỗi đơn của sản phẩm sau khuyến mãi",
                        BigDecimal.valueOf(sku.profitAfter()), VND, SOURCE_PROMOTION);
                    builder.fact("promo.product_units_per_order", "Số sản phẩm mỗi đơn để đạt điều kiện",
                        BigDecimal.valueOf(sku.unitsPerOrder()), UNITS, SOURCE_PROMOTION);
                });
        }
        for (PromotionCheck check : simulation.checks()) {
            String floor = switch (check.severity()) {
                case CRITICAL -> FLOOR_RISKY;
                case WARNING -> FLOOR_NEEDS_IMPROVEMENT;
                default -> null;
            };
            builder.finding(check.code(), check.severity(), check.message(), true, floor);
        }
        if (simulation.missingCostCount() > 0 || !simulation.missingFeeTypes().isEmpty()) {
            builder.lower(AiConfidence.MEDIUM);
        }
    }

    private Optional<CostProfileResponse> loadCostProfile(UUID workspaceId, UUID productId, UUID shopId, Builder builder) {
        try {
            return costProfileService.getByProduct(workspaceId, productId).stream()
                .filter(profile -> shopId.equals(profile.shopId()))
                .findFirst();
        } catch (FeatureNotAvailableException | FeatureLockedException e) {
            builder.pricingLocked = true;
            builder.notes.add(NOTE_PRICING_LOCKED);
            builder.lower(AiConfidence.LOW);
            return Optional.empty();
        }
    }

    private static PricingRequest pricingRequest(UUID shopId, Long price, Long cost, Long shipping, Long adCost,
                                                 BigDecimal deliveredRatePct, BigDecimal target) {
        return new PricingRequest(shopId, price, cost, shipping, null, null, adCost, null, deliveredRatePct,
            target);
    }

    private Optional<BigDecimal> deliveredRate(ShopOrderStatsResponse stats) {
        long settled = stats.completedOrders() + stats.cancelledOrders();
        if (settled < settings.minOrdersForDeliveredRate() || stats.completedOrders() == 0) {
            return Optional.empty();
        }
        return Optional.of(ratio(stats.completedOrders(), settled));
    }

    private static Map<String, Object> shopObject(ShopPricingProfile shop) {
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("channel", shop.channel().toJson());
        object.put("shop_type", shop.shopType().toJson());
        object.put("business_entity", shop.businessEntity().toJson());
        return object;
    }

    private static BigDecimal ratio(long part, long total) {
        return BigDecimal.valueOf(part).multiply(HUNDRED).divide(BigDecimal.valueOf(total), PERCENT_SCALE,
            RoundingMode.HALF_UP);
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.setScale(PERCENT_SCALE, RoundingMode.HALF_UP);
    }

    private static String excerpt(String text) {
        if (text == null || text.length() <= DESCRIPTION_EXCERPT) {
            return text;
        }
        return text.substring(0, DESCRIPTION_EXCERPT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static final class Builder {
        private final AiTemplate template;
        private final Map<String, Map<String, Object>> objects = new LinkedHashMap<>();
        private final List<AiFact> facts = new ArrayList<>();
        private final List<AiFinding> findings = new ArrayList<>();
        private final List<String> notes = new ArrayList<>();
        private final List<String> patchFields = new ArrayList<>();
        private AiConfidence ceiling = AiConfidence.HIGH;
        private boolean pricingLocked;
        private BigDecimal targetMarginPct;

        private Builder(AiTemplate template) {
            this.template = template;
        }

        private void finding(String code, String severity, String message, boolean priceRelated, String floor) {
            boolean enforce = floor != null && (!priceRelated || PRICE_TEMPLATES.contains(template));
            findings.add(new AiFinding(code, severity, message, enforce ? floor : null));
        }

        private void fact(String key, String label, BigDecimal value, String unit, String source) {
            facts.add(new AiFact(key, label, value, unit, source));
        }

        private Optional<BigDecimal> value(String key) {
            return facts.stream().filter(fact -> fact.key().equals(key)).map(AiFact::value).findFirst();
        }

        private void lower(AiConfidence limit) {
            ceiling = ceiling.atMost(limit);
        }
    }
}
