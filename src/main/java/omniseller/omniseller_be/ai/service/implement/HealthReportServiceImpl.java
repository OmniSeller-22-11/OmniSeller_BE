package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.dto.response.HealthItem;
import omniseller.omniseller_be.ai.dto.response.HealthReportResponse;
import omniseller.omniseller_be.ai.dto.response.HealthSection;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.radar.RadarPreview;
import omniseller.omniseller_be.ai.radar.RadarSignal;
import omniseller.omniseller_be.ai.service.HealthReportService;
import omniseller.omniseller_be.ai.service.RadarService;
import omniseller.omniseller_be.common.service.EntitlementService;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.service.ShopService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class HealthReportServiceImpl implements HealthReportService {

    private static final int MAX_ITEMS = 5;

    private static final List<Group> GROUPS = List.of(
        new Group("loss_skus", ReminderType.PRICE_BELOW_BREAKEVEN, "pricing", "SKU lỗ sau phí",
            "Sản phẩm bán ra đang lỗ sau phí sàn và giá vốn"),
        new Group("losing_campaigns", ReminderType.ADS_BELOW_BREAKEVEN, "ads", "Chiến dịch dưới hoà vốn",
            "Quảng cáo có ROAS dưới mức hoà vốn 3 ngày liền"),
        new Group("listing_violations", ReminderType.LISTING_VIOLATION, "content_check", "Listing vi phạm",
            "Tiêu đề, mô tả có từ dễ bị sàn ẩn hoặc khoá"));

    private final RadarService radarService;
    private final ShopService shopService;
    private final EntitlementService entitlementService;
    private final RadarProperties properties;
    private final Clock clock;

    @Autowired
    public HealthReportServiceImpl(RadarService radarService,
                                   ShopService shopService,
                                   EntitlementService entitlementService,
                                   RadarProperties properties) {
        this(radarService, shopService, entitlementService, properties, Clock.systemUTC());
    }

    HealthReportServiceImpl(RadarService radarService,
                            ShopService shopService,
                            EntitlementService entitlementService,
                            RadarProperties properties,
                            Clock clock) {
        this.radarService = radarService;
        this.shopService = shopService;
        this.entitlementService = entitlementService;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public HealthReportResponse build(UUID workspaceId) {
        List<ShopResponse> shops = shopService.getShops(workspaceId);
        Instant firstSync = shops.stream().map(ShopResponse::lastSyncedAt).filter(Objects::nonNull)
            .min(Comparator.naturalOrder()).orElse(null);
        int synced = (int) shops.stream().filter(shop -> shop.lastSyncedAt() != null).count();
        if (firstSync == null) {
            return new HealthReportResponse(clock.instant(), false, shops.size(), 0, null, properties.salesWindowDays(),
                0, 0, List.of());
        }
        EnumSet<ReminderType> types = EnumSet.noneOf(ReminderType.class);
        GROUPS.forEach(group -> types.add(group.type()));
        RadarPreview preview = radarService.preview(workspaceId, types);
        List<HealthSection> sections = GROUPS.stream().map(group -> section(group, preview)).toList();
        return new HealthReportResponse(clock.instant(), true, shops.size(), synced, firstSync,
            properties.salesWindowDays(), preview.productCount(), preview.soldProductCount(), sections);
    }

    private HealthSection section(Group group, RadarPreview preview) {
        if (preview.locked().contains(group.type())) {
            return new HealthSection(group.key(), group.title(), group.description(), true,
                entitlementService.minimumPlanFor(group.feature()).orElse(null), false, 0, 0, List.of());
        }
        List<RadarSignal> signals = preview.signals().stream()
            .filter(signal -> signal.type() == group.type())
            .sorted(Comparator.comparingLong(RadarSignal::impactWeekly).reversed())
            .toList();
        long total = signals.stream().mapToLong(RadarSignal::impactWeekly).sum();
        List<HealthItem> items = signals.stream().limit(MAX_ITEMS)
            .map(signal -> new HealthItem(signal.title(), signal.subtitle(), signal.impactWeekly(), signal.confidence(),
                signal.basis(), signal.suggestion(), signal.actionPath()))
            .toList();
        return new HealthSection(group.key(), group.title(), group.description(), false, null,
            preview.failed().contains(group.type()), signals.size(), total, items);
    }

    private record Group(String key, ReminderType type, String feature, String title, String description) {
    }
}
