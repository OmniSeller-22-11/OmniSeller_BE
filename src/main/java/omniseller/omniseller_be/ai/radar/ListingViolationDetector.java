package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.content.dto.request.ContentScanRequest;
import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.content.dto.response.ContentScanResponse;
import omniseller.omniseller_be.content.service.ContentScanService;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class ListingViolationDetector implements RadarDetector {

    private static final String CRITICAL = "critical";

    private final ContentScanService contentScanService;

    public ListingViolationDetector(ContentScanService contentScanService) {
        this.contentScanService = contentScanService;
    }

    @Override
    public String feature() {
        return "content_check";
    }

    @Override
    public ReminderType type() {
        return ReminderType.LISTING_VIOLATION;
    }

    @Override
    public List<RadarSignal> detect(RadarContext context) {
        RadarProperties properties = context.properties();
        Map<UUID, RadarContext.ProductTotals> totals = context.productTotals();
        List<ProductResponse> candidates = context.products().stream()
            .filter(product -> context.reportMode() || totals.containsKey(product.id()))
            .sorted(Comparator.comparingLong((ProductResponse product) -> revenue(totals, product.id())).reversed())
            .limit(properties.maxListingScans())
            .toList();
        Set<String> workspaceChannels = new LinkedHashSet<>();
        context.shops().forEach(shop -> workspaceChannels.add(shop.channel()));
        List<RadarSignal> signals = new ArrayList<>();
        for (ProductResponse product : candidates) {
            RadarContext.ProductTotals sold = totals.get(product.id());
            long weeklyProfit = sold == null ? 0 : context.weekly(context.estimatedProfit(sold.profit(), sold.revenue()));
            long impact = Math.round(weeklyProfit * properties.confidence().listing().doubleValue());
            if (!context.reportMode() && impact < properties.minImpact()) {
                continue;
            }
            String text = text(product, properties.maxTextLength());
            Set<String> channels = sold == null ? workspaceChannels : context.channelsOf(product.id());
            for (String channel : channels) {
                ContentScanResponse scan = contentScanService.scan(context.workspaceId(), new ContentScanRequest(text, channel));
                if (scan.criticalCount() == 0) {
                    continue;
                }
                ContentRuleHit hit = scan.hits().stream().filter(item -> CRITICAL.equals(item.severity())).findFirst()
                    .orElse(scan.hits().get(0));
                signals.add(new RadarSignal(ReminderType.LISTING_VIOLATION, Severity.WARNING,
                    "product:" + product.id(), context.singleShopOf(product.id()), product.id(),
                    "\"" + product.name() + "\" có " + scan.criticalCount() + " lỗi có thể bị ẩn trên " + channel,
                    "Từ \"" + hit.matched() + "\": " + (hit.label() == null ? hit.code() : hit.label()),
                    hit.replacement() == null || hit.replacement().isBlank()
                        ? "Bỏ \"" + hit.matched() + "\" khỏi tiêu đề và mô tả"
                        : "Đổi \"" + hit.matched() + "\" thành \"" + hit.replacement() + "\"",
                    "Sửa nội dung", "/products/" + product.id() + "/edit", weeklyProfit,
                    properties.confidence().listing(),
                    "Lãi tuần của sản phẩm " + RadarFormat.vnd(weeklyProfit) + " × khả năng bị ẩn listing "
                        + RadarFormat.decimal(properties.confidence().listing()) + " = " + RadarFormat.vnd(impact)));
                break;
            }
        }
        return signals;
    }

    private static long revenue(Map<UUID, RadarContext.ProductTotals> totals, UUID productId) {
        RadarContext.ProductTotals sold = totals.get(productId);
        return sold == null ? 0 : sold.revenue();
    }

    private static String text(ProductResponse product, int maxLength) {
        String body = product.name() + "\n" + (product.description() == null ? "" : product.description());
        return body.length() > maxLength ? body.substring(0, maxLength) : body;
    }
}
