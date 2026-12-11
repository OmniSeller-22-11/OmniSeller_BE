package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.dto.response.HealthReportResponse;
import omniseller.omniseller_be.ai.dto.response.HealthSection;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.ai.radar.RadarFixtures;
import omniseller.omniseller_be.ai.radar.RadarPreview;
import omniseller.omniseller_be.ai.radar.RadarSignal;
import omniseller.omniseller_be.ai.service.RadarService;
import omniseller.omniseller_be.common.service.EntitlementService;
import omniseller.omniseller_be.shop.service.ShopService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static omniseller.omniseller_be.ai.radar.RadarFixtures.NOW;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_A;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_B;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.WORKSPACE_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HealthReportServiceImplTest {

    private final RadarService radarService = mock(RadarService.class);
    private final ShopService shopService = mock(ShopService.class);
    private final EntitlementService entitlementService = mock(EntitlementService.class);

    @Test
    void reportWaitsForTheFirstSync() {
        when(shopService.getShops(WORKSPACE_ID)).thenReturn(List.of(new omniseller.omniseller_be.shop.dto.response.ShopResponse(
            SHOP_A, "shopee", "A", null, "syncing", null, 0, null)));

        HealthReportResponse report = service().build(WORKSPACE_ID);

        assertFalse(report.ready());
        assertEquals(1, report.shopCount());
        assertTrue(report.sections().isEmpty());
        verify(radarService, never()).preview(any(), any());
    }

    @Test
    void reportGroupsLossesCampaignsAndListingsWithLockedGroupsNamingThePlan() {
        when(shopService.getShops(WORKSPACE_ID)).thenReturn(List.of(
            synced(SHOP_A, 2), new omniseller.omniseller_be.shop.dto.response.ShopResponse(SHOP_B, "tiktok_shop", "B",
                null, "syncing", null, 0, null)));
        List<RadarSignal> signals = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            signals.add(signal(ReminderType.PRICE_BELOW_BREAKEVEN, i * 10_000L));
        }
        signals.add(signal(ReminderType.LISTING_VIOLATION, 0));
        when(radarService.preview(any(), any())).thenReturn(new RadarPreview(signals,
            Set.of(ReminderType.ADS_BELOW_BREAKEVEN), Set.of(), 12, 7));
        when(entitlementService.minimumPlanFor("ads")).thenReturn(Optional.of("highclass"));

        HealthReportResponse report = service().build(WORKSPACE_ID);

        assertTrue(report.ready());
        assertEquals(2, report.shopCount());
        assertEquals(1, report.syncedShopCount());
        assertEquals(NOW.minus(Duration.ofHours(2)), report.firstSyncAt());
        assertEquals(12, report.productCount());
        assertEquals(7, report.soldProductCount());
        HealthSection losses = report.sections().get(0);
        assertEquals("loss_skus", losses.key());
        assertEquals(7, losses.count());
        assertEquals(5, losses.items().size());
        assertEquals(70_000, losses.items().get(0).impactWeekly());
        assertEquals(280_000, losses.weeklyTotal());
        HealthSection campaigns = report.sections().get(1);
        assertTrue(campaigns.locked());
        assertEquals("highclass", campaigns.requiredPlan());
        assertEquals(1, report.sections().get(2).count());
    }

    private static omniseller.omniseller_be.shop.dto.response.ShopResponse synced(UUID id, int hoursAgo) {
        return new omniseller.omniseller_be.shop.dto.response.ShopResponse(id, "shopee", "A", null, "connected",
            NOW.minus(Duration.ofHours(hoursAgo)), 3, null);
    }

    private static RadarSignal signal(ReminderType type, long impact) {
        return new RadarSignal(type, Severity.CRITICAL, "product:" + UUID.randomUUID(), null, null, "t" + impact, "s",
            "do", "Xử lý", "/pricing", impact, new BigDecimal("0.9"), "basis");
    }

    private HealthReportServiceImpl service() {
        return new HealthReportServiceImpl(radarService, shopService, entitlementService, RadarFixtures.properties(),
            Clock.fixed(NOW, ZoneOffset.UTC));
    }
}
