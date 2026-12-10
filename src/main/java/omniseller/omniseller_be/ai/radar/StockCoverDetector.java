package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class StockCoverDetector implements RadarDetector {

    private static final int WEEK_DAYS = 7;

    @Override
    public String feature() {
        return "product";
    }

    @Override
    public ReminderType type() {
        return ReminderType.STOCK_LOW;
    }

    @Override
    public List<RadarSignal> detect(RadarContext context) {
        RadarProperties properties = context.properties();
        Map<UUID, RadarContext.ProductTotals> totals = context.productTotals();
        int days = context.sales().days();
        List<RadarSignal> signals = new ArrayList<>();
        for (ProductResponse product : context.products()) {
            boolean ownLeadTime = product.leadTimeDays() != null && product.leadTimeDays() > 0;
            int leadTime = ownLeadTime ? product.leadTimeDays() : properties.leadTimeDays();
            RadarContext.ProductTotals sold = totals.get(product.id());
            if (sold == null || sold.units() <= 0) {
                continue;
            }
            double velocity = sold.units() / (double) days;
            int stock = product.stock() == null ? 0 : Math.max(0, product.stock());
            double daysLeft = stock / velocity;
            if (daysLeft >= leadTime) {
                continue;
            }
            double shortDays = Math.min(WEEK_DAYS, leadTime - daysLeft);
            boolean costed = sold.profit() != null && sold.profit() > 0;
            long unitProfit = context.estimatedProfit(sold.profit(), sold.revenue()) / sold.units();
            long weekly = Math.round(velocity * shortDays * unitProfit);
            if (!context.worthShowing(weekly)) {
                continue;
            }
            long reorder = (long) Math.ceil(velocity * (leadTime + WEEK_DAYS) - stock);
            String title = stock == 0 ? "\"" + product.name() + "\" đã hết hàng"
                : "\"" + product.name() + "\" sắp hết hàng trước khi kịp nhập";
            signals.add(new RadarSignal(ReminderType.STOCK_LOW, stock == 0 ? Severity.CRITICAL : Severity.WARNING,
                "product:" + product.id(), context.singleShopOf(product.id()), product.id(), title,
                "Còn " + RadarFormat.number(stock) + " sp, bán " + RadarFormat.decimal(velocity) + " sp/ngày",
                "Nhập thêm ít nhất " + RadarFormat.number(Math.max(1, reorder)) + " sp để đủ bán "
                    + (leadTime + WEEK_DAYS) + " ngày",
                "Kiểm tra kho", "/products/" + product.id() + "/edit", weekly, properties.confidence().stock(),
                "Bán " + RadarFormat.decimal(velocity) + " sp/ngày (" + days + " ngày qua), còn "
                    + RadarFormat.number(stock) + " sp → hết sau " + RadarFormat.decimal(daysLeft)
                    + " ngày. Nhập hàng mất " + leadTime + " ngày" + (ownLeadTime ? "" : " (mặc định, đặt riêng ở trang sửa sản phẩm)")
                    + " → thiếu hàng " + RadarFormat.decimal(shortDays)
                    + " ngày × lãi " + RadarFormat.vnd(unitProfit) + "/sp"
                    + (costed ? "" : " (ước tính " + RadarFormat.decimal(properties.defaultMarginPct())
                        + "% giá bán vì chưa có giá vốn)")));
        }
        return signals;
    }
}
