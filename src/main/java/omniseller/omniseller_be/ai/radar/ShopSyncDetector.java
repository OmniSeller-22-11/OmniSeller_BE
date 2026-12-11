package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Component
public class ShopSyncDetector implements RadarDetector {

    private static final String NEEDS_RECONNECT = "needs_reconnect";
    private static final String SYNC_ERROR = "sync_error";

    @Override
    public String feature() {
        return "workspace";
    }

    @Override
    public ReminderType type() {
        return ReminderType.SHOP_SYNC;
    }

    @Override
    public List<RadarSignal> detect(RadarContext context) {
        RadarProperties properties = context.properties();
        List<RadarSignal> signals = new ArrayList<>();
        for (ShopResponse shop : context.shops()) {
            String title;
            String suggestion;
            BigDecimal confidence;
            Severity severity;
            if (NEEDS_RECONNECT.equals(shop.connectionStatus())) {
                title = "Gian hàng " + shop.shopName() + " mất kết nối";
                suggestion = "Kết nối lại để đồng bộ đơn, tồn kho và giá";
                confidence = properties.confidence().reconnect();
                severity = Severity.CRITICAL;
            } else if (SYNC_ERROR.equals(shop.connectionStatus())) {
                title = "Đồng bộ gian hàng " + shop.shopName() + " đang lỗi";
                suggestion = "Mở Gian hàng để xem lỗi và đồng bộ lại";
                confidence = properties.confidence().syncError();
                severity = Severity.WARNING;
            } else if (shop.tokenExpiresAt() != null
                && shop.tokenExpiresAt().isBefore(context.now().plus(Duration.ofDays(properties.tokenWarningDays())))) {
                LocalDate expires = shop.tokenExpiresAt().atZone(ZoneId.of(properties.zone())).toLocalDate();
                title = "Kết nối " + shop.shopName() + " hết hạn ngày " + RadarFormat.date(expires);
                suggestion = "Gia hạn kết nối trước " + RadarFormat.date(expires) + " để không gián đoạn đồng bộ";
                confidence = properties.confidence().tokenExpiring();
                severity = Severity.WARNING;
            } else {
                continue;
            }
            long weekly = context.weeklyShopProfit(shop.id());
            signals.add(new RadarSignal(ReminderType.SHOP_SYNC, severity, "shop:" + shop.id(), shop.id(), null, title,
                "Đơn và tồn kho của gian hàng có thể không cập nhật", suggestion, "Mở gian hàng", "/stores", weekly,
                confidence,
                "Lãi tuần ước tính của gian hàng " + RadarFormat.vnd(weekly) + " × khả năng bị ảnh hưởng "
                    + RadarFormat.decimal(confidence)));
        }
        return signals;
    }
}
