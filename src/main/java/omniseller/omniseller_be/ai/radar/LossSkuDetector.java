package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
public class LossSkuDetector implements RadarDetector {

    @Override
    public String feature() {
        return "pricing";
    }

    @Override
    public ReminderType type() {
        return ReminderType.PRICE_BELOW_BREAKEVEN;
    }

    @Override
    public List<RadarSignal> detect(RadarContext context) {
        RadarProperties properties = context.properties();
        boolean feesKnown = context.sales().missingFeeTypes() == null || context.sales().missingFeeTypes().isEmpty();
        BigDecimal confidence = feesKnown ? properties.confidence().lossSku() : properties.confidence().missingFees();
        List<RadarSignal> signals = new ArrayList<>();
        for (RadarContext.ProductTotals sold : context.productTotals().values()) {
            if (sold.profit() == null || sold.profit() >= 0 || sold.units() <= 0) {
                continue;
            }
            long weekly = context.weekly(-sold.profit());
            if (weekly < properties.minImpact()) {
                continue;
            }
            long perUnit = Math.max(1, -sold.profit() / sold.units());
            signals.add(new RadarSignal(ReminderType.PRICE_BELOW_BREAKEVEN, Severity.CRITICAL,
                "product:" + sold.productId(), context.singleShopOf(sold.productId()), sold.productId(),
                "\"" + sold.name() + "\" đang bán dưới giá hoà vốn",
                "Lỗ " + RadarFormat.vnd(perUnit) + " mỗi sản phẩm sau phí sàn và giá vốn",
                "Tăng giá ít nhất " + RadarFormat.vnd(perUnit) + " hoặc xem lại phí, giá vốn của SKU "
                    + (sold.sku() == null ? "" : sold.sku()),
                "Xử lý", "/pricing?product=" + sold.productId(), weekly, confidence,
                context.sales().days() + " ngày qua bán " + RadarFormat.number(sold.units()) + " sp, doanh thu "
                    + RadarFormat.vnd(sold.revenue()) + ", lãi sau phí và giá vốn " + RadarFormat.vnd(sold.profit())
                    + " → " + RadarFormat.vnd(weekly) + "/tuần"
                    + (feesKnown ? "" : " (thiếu một số loại phí sàn nên độ tin cậy thấp hơn)")));
        }
        return signals;
    }
}
