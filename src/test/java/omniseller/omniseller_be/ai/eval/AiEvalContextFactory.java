package omniseller.omniseller_be.ai.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.request.AiPriceInputs;
import omniseller.omniseller_be.ai.service.implement.AiContextAssemblerImpl;
import omniseller.omniseller_be.order.dto.response.ShopOrderStatsResponse;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.service.CostProfileService;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.product.service.implement.PricingServiceImpl;
import omniseller.omniseller_be.product.service.implement.ProfitCalculatorImpl;
import omniseller.omniseller_be.shop.dto.response.ShopPricingProfile;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import omniseller.omniseller_be.shop.service.ShopService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class AiEvalContextFactory {

    private static final UUID WORKSPACE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final UUID PRODUCT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e2");
    private static final UUID SHOP_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e3");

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

        AiContextAssemblerImpl assembler = new AiContextAssemblerImpl(productService,
            new PricingServiceImpl(shopService, feeScheduleService, new ProfitCalculatorImpl()), costProfileService,
            shopService, orderService, AiTestFixtures.GUARDRAILS,
            AiTestFixtures.properties("ollama", null, "http://localhost", false, "target"));
        AiInteractionRequest request = new AiInteractionRequest(
            hasProduct ? PRODUCT_ID : null,
            hasShop ? SHOP_ID : null,
            spec.path("contextLabel").asText(null),
            spec.path("selected").asText(),
            spec.path("question").asText(),
            template,
            spec.path("screen").asText(null),
            priceInputs(spec.path("priceInputs")));
        return assembler.assemble(WORKSPACE_ID, request);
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
