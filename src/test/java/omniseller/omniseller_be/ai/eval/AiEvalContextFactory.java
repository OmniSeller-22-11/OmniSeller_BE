package omniseller.omniseller_be.ai.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import omniseller.omniseller_be.ads.config.AdsProperties;
import omniseller.omniseller_be.ads.dto.AdWindowTotals;
import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.ads.enums.ChannelAdType;
import omniseller.omniseller_be.ads.repository.AdCampaignDailyRepository;
import omniseller.omniseller_be.ads.repository.AdCampaignRepository;
import omniseller.omniseller_be.ads.service.implement.AdCampaignServiceImpl;
import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.request.AiPriceInputs;
import omniseller.omniseller_be.ai.service.implement.AiContextAssemblerImpl;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.order.dto.response.ShopOrderStatsResponse;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.product.service.implement.PricingServiceImpl;
import omniseller.omniseller_be.product.service.implement.ProfitCalculatorImpl;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class AiEvalContextFactory {

    private static final UUID WORKSPACE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final UUID PRODUCT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e2");
    private static final UUID SHOP_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e3");
    private static final UUID CAMPAIGN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e4");
    private static final String ZONE = "Asia/Ho_Chi_Minh";
    public static final AdsProperties ADS = new AdsProperties(ZONE, 7, 30, 30, 3, 20, 1000, BigDecimal.TEN);

    private AiEvalContextFactory() {
    }

    public static ObjectNode merge(JsonNode defaults, JsonNode spec) {
        ObjectNode merged = defaults == null ? AiTestFixtures.OBJECT_MAPPER.createObjectNode() : defaults.deepCopy();
        Iterator<Map.Entry<String, JsonNode>> fields = spec.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            merged.set(field.getKey(), field.getValue());
        }
        return merged;
    }

    public static AiContext build(String template, JsonNode spec) {
        ProductService productService = mock(ProductService.class);
        ShopService shopService = mock(ShopService.class);
        OrderService orderService = mock(OrderService.class);
        CostProfileService costProfileService = mock(CostProfileService.class);
        FeeScheduleService feeScheduleService = mock(FeeScheduleService.class);

        boolean hasProduct = spec.path("product").asBoolean(true);
        boolean hasShop = spec.path("shop").asBoolean(true);
        when(productService.getProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(product(spec));
        when(shopService.getPricingProfile(WORKSPACE_ID, SHOP_ID)).thenReturn(new ShopPricingProfile(SHOP_ID,
            Channel.valueOf(spec.path("channel").asText("shopee").toUpperCase(Locale.ROOT)),
            ShopType.valueOf(spec.path("shopType").asText("normal").toUpperCase(Locale.ROOT)),
            BusinessEntity.valueOf(spec.path("businessEntity").asText("household").toUpperCase(Locale.ROOT))));
        JsonNode orders = spec.path("orders");
        when(orderService.getShopOrderStats(any(), any(), anyInt())).thenReturn(new ShopOrderStatsResponse(30,
            orders.path("orders").asLong(0), orders.path("gmv").asLong(0), orders.path("completed").asLong(0),
            orders.path("cancelled").asLong(0), orders.path("span").asInt(0)));
        when(costProfileService.getByProduct(WORKSPACE_ID, PRODUCT_ID)).thenReturn(List.of(new CostProfileResponse(
            UUID.randomUUID(), PRODUCT_ID, "", "", SHOP_ID, "", BigDecimal.ZERO,
            spec.path("shippingCost").asLong(0), spec.path("adCostPerOrder").asLong(0), 0L, BigDecimal.ZERO, 0L,
            Instant.now())));
        when(feeScheduleService.resolve(any(), any(), any(), any(), any())).thenReturn(fees(spec));
        PricingService pricingService = new PricingServiceImpl(shopService, feeScheduleService,
            new ProfitCalculatorImpl());

        AdCampaignServiceImpl adCampaignService = adCampaignService(spec.path("campaign"), productService,
            costProfileService, pricingService);
        AiContextAssemblerImpl assembler = new AiContextAssemblerImpl(productService, pricingService,
            costProfileService, shopService, orderService, adCampaignService, AiTestFixtures.GUARDRAILS,
            AiTestFixtures.properties("ollama", null, "http://localhost", false, "target"));
        boolean hasCampaign = !spec.path("campaign").isMissingNode() && !spec.path("campaign").isNull();
        AiInteractionRequest request = new AiInteractionRequest(
            hasProduct && !hasCampaign ? PRODUCT_ID : null,
            hasShop && !hasCampaign ? SHOP_ID : null,
            spec.path("contextLabel").asText(null),
            spec.path("selected").asText(),
            spec.path("question").asText(),
            template,
            spec.path("screen").asText(null),
            priceInputs(spec.path("priceInputs")),
            hasCampaign ? CAMPAIGN_ID : null);
        return assembler.assemble(WORKSPACE_ID, request);
    }

    private static AdCampaignServiceImpl adCampaignService(JsonNode campaignSpec, ProductService productService,
                                                           CostProfileService costProfileService,
                                                           PricingService pricingService) {
        AdCampaignRepository campaigns = mock(AdCampaignRepository.class);
        AdCampaignDailyRepository daily = mock(AdCampaignDailyRepository.class);
        if (!campaignSpec.isMissingNode() && !campaignSpec.isNull()) {
            Workspace workspace = new Workspace();
            workspace.setId(WORKSPACE_ID);
            Product product = new Product();
            product.setId(PRODUCT_ID);
            Shop shop = new Shop();
            shop.setId(SHOP_ID);
            AdCampaign campaign = new AdCampaign();
            campaign.setId(CAMPAIGN_ID);
            campaign.setWorkspace(workspace);
            campaign.setProduct(product);
            campaign.setShop(shop);
            campaign.setName(campaignSpec.path("name").asText("GMV Max Bình giữ nhiệt"));
            campaign.setChannelAdType(ChannelAdType.SHOPEE_ADS);
            campaign.setDailyBudget(campaignSpec.path("budget").asLong(150_000));
            when(campaigns.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign));
            JsonNode lastDays = campaignSpec.path("lastDataDaysAgo");
            LocalDate today = LocalDate.now(ZoneId.of(ZONE));
            when(daily.lastStatDate(CAMPAIGN_ID)).thenReturn(lastDays.isMissingNode() || lastDays.isNull()
                ? Optional.empty() : Optional.of(today.minusDays(lastDays.asLong())));
            when(daily.totals(eq(CAMPAIGN_ID), any(), any())).thenAnswer(invocation -> {
                LocalDate from = invocation.getArgument(1);
                LocalDate to = invocation.getArgument(2);
                long days = ChronoUnit.DAYS.between(from, to) + 1;
                JsonNode window = days <= ADS.shortWindowDays() ? campaignSpec.path("short") : campaignSpec.path("long");
                return new AdWindowTotals(window.path("spend").asLong(0), window.path("gmv").asLong(0),
                    window.path("orders").asLong(0), window.path("days").asLong(0), from, to);
            });
        }
        return new AdCampaignServiceImpl(campaigns, daily, mock(ProductRepository.class), mock(ShopRepository.class),
            mock(WorkspaceRepository.class), mock(FeatureGateService.class), productService, costProfileService,
            pricingService, ADS);
    }

    private static AiPriceInputs priceInputs(JsonNode inputs) {
        if (inputs.isMissingNode() || inputs.isNull()) {
            return null;
        }
        return new AiPriceInputs(optionalLong(inputs, "price"), optionalLong(inputs, "costOfGoods"),
            optionalLong(inputs, "shippingCost"), optionalLong(inputs, "adCostPerOrder"),
            inputs.hasNonNull("targetMarginPct") ? new BigDecimal(inputs.path("targetMarginPct").asText()) : null);
    }

    private static Long optionalLong(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asLong();
    }

    private static ProductResponse product(JsonNode spec) {
        List<String> images = new ArrayList<>();
        for (int index = 0; index < spec.path("imageCount").asInt(3); index++) {
            images.add("image-" + index + ".jpg");
        }
        List<String> tags = new ArrayList<>();
        spec.path("tags").forEach(tag -> tags.add(tag.asText()));
        JsonNode cost = spec.path("cost");
        return new ProductResponse(PRODUCT_ID, spec.path("sku").asText("SKU-EVAL"),
            spec.path("name").asText("Bình giữ nhiệt inox 304 900ml"), spec.path("description").asText(null),
            spec.path("category").asText("Nhà cửa > Bình nước"), null, images, tags,
            spec.path("price").asLong(200_000), null, cost.isMissingNode() || cost.isNull() ? null : cost.asLong(),
            spec.path("stock").asInt(40), "safe", "active", Instant.now(), Instant.now());
    }

    private static FeeResolution fees(JsonNode spec) {
        List<FeeLine> lines = new ArrayList<>();
        for (JsonNode fee : spec.path("fees")) {
            JsonNode cap = fee.path("cap");
            lines.add(new FeeLine(FeeType.valueOf(fee.path("type").asText().toUpperCase(Locale.ROOT)),
                new BigDecimal(fee.path("ratePct").asText("0")), fee.path("fixed").asLong(0),
                cap.isMissingNode() || cap.isNull() ? null : cap.asLong(), FeeBase.PRICE, null));
        }
        List<FeeType> missing = new ArrayList<>();
        spec.path("missingFees").forEach(type -> missing.add(FeeType.valueOf(type.asText().toUpperCase(Locale.ROOT))));
        return new FeeResolution(lines, missing);
    }
}
