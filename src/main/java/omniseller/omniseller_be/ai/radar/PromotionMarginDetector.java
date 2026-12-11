package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.promotion.dto.response.PromotionResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSimulationResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSkuResult;
import omniseller.omniseller_be.promotion.service.PromotionService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class PromotionMarginDetector implements RadarDetector {

    private static final String ACTIVE = "active";
    private static final int WEEK_DAYS = 7;
    private static final Map<String, String> PROMO_LABELS = Map.of(
        "voucher", "mã giảm giá", "flash_sale", "flash sale", "combo", "combo");

    private final PromotionService promotionService;

    public PromotionMarginDetector(PromotionService promotionService) {
        this.promotionService = promotionService;
    }

    @Override
    public String feature() {
        return "promotion";
    }

    @Override
    public ReminderType type() {
        return ReminderType.PROMOTION_NEGATIVE_MARGIN;
    }

    @Override
    public List<RadarSignal> detect(RadarContext context) {
        RadarProperties properties = context.properties();
        List<RadarSignal> signals = new ArrayList<>();
        for (PromotionResponse promotion : promotionService.getByWorkspace(context.workspaceId())) {
            if (!ACTIVE.equals(promotion.status()) || promotion.endsAt() != null && promotion.endsAt().isBefore(context.now())
                || promotion.lossSkuCount() != null && promotion.lossSkuCount() == 0
                || promotion.appliedShopIds() == null || promotion.appliedShopIds().isEmpty()) {
                continue;
            }
            long weeklyLoss = 0;
            long perOrderLoss = 0;
            int lossSkus = 0;
            BigDecimal safeDiscount = null;
            for (String shopValue : promotion.appliedShopIds()) {
                UUID shopId = UUID.fromString(shopValue);
                PromotionSimulationResponse simulation = promotionService.simulateSaved(context.workspaceId(),
                    promotion.id(), shopId);
                safeDiscount = safeDiscount == null ? simulation.safeDiscountValue() : safeDiscount;
                for (PromotionSkuResult sku : simulation.skus()) {
                    if (sku.profitAfter() == null || sku.profitAfter() >= 0) {
                        continue;
                    }
                    lossSkus++;
                    perOrderLoss += -sku.profitAfter();
                    double weeklyOrders = context.units(shopId, sku.productId()) * (double) WEEK_DAYS
                        / context.sales().days() / Math.max(1, sku.unitsPerOrder());
                    weeklyLoss += Math.round(-sku.profitAfter() * weeklyOrders);
                }
            }
            if (lossSkus == 0) {
                continue;
            }
            boolean hasSales = weeklyLoss > 0;
            long impact = hasSales ? weeklyLoss : perOrderLoss;
            BigDecimal confidence = hasSales ? properties.confidence().promotion()
                : properties.confidence().promotionNoSales();
            String code = PROMO_LABELS.getOrDefault(promotion.promoType(), "khuyến mãi");
            UUID shopId = promotion.appliedShopIds().size() == 1 ? UUID.fromString(promotion.appliedShopIds().get(0)) : null;
            signals.add(new RadarSignal(ReminderType.PROMOTION_NEGATIVE_MARGIN, Severity.CRITICAL,
                "promotion:" + promotion.id(), shopId, null,
                "Chương trình " + code + " làm " + lossSkus + " SKU bán lỗ",
                "Lỗ " + RadarFormat.vnd(perOrderLoss) + " nếu mỗi SKU lỗ có 1 đơn",
                safeDiscount != null
                    ? "Giảm mức giảm xuống " + RadarFormat.decimal(safeDiscount) + " hoặc bỏ các SKU lỗ khỏi chương trình"
                    : "Bỏ các SKU lỗ khỏi chương trình hoặc giảm mức giảm",
                "Xử lý", "/promotions?promotion=" + promotion.id(), impact, confidence,
                hasSales
                    ? "Lỗ mỗi đơn của từng SKU × số đơn/tuần theo " + context.sales().days()
                        + " ngày bán gần nhất = " + RadarFormat.vnd(impact) + "/tuần"
                    : "Chưa có đơn gần đây nên tạm tính 1 đơn mỗi SKU lỗ/tuần = " + RadarFormat.vnd(impact)));
        }
        return signals;
    }
}
