package omniseller.omniseller_be.shop.service.implement;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.common.event.SyncJobFailedEvent;
import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.service.MailService;
import omniseller.omniseller_be.shop.SyncTestFixtures;
import omniseller.omniseller_be.shop.config.SyncConfig;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.workspace.service.WorkspaceService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SyncFailureNotifierImplTest {

    private static final Instant NOW = Instant.parse("2026-12-11T01:30:00Z");
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();

    private final ShopRepository shops = mock(ShopRepository.class);
    private final WorkspaceService workspaces = mock(WorkspaceService.class);
    private final MailService mail = mock(MailService.class);
    private final SyncFailureNotifierImpl notifier = new SyncFailureNotifierImpl(shops, workspaces, mail,
        SyncConfig.loadFailureEmail(new ObjectMapper()), SyncTestFixtures.properties(), Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void ownersGetOneEmailPerShopWithinTheCooldown() {
        Shop shop = new Shop();
        shop.setShopName("Shopee <Chính>");
        shop.setChannel(Channel.SHOPEE);
        when(mail.configured()).thenReturn(true);
        when(mail.send(any())).thenReturn(true);
        when(shops.findById(SHOP_ID)).thenReturn(Optional.of(shop));
        when(workspaces.ownerEmails(WORKSPACE_ID)).thenReturn(List.of("owner@shop.vn", "partner@shop.vn"));
        when(shops.claimSyncAlert(eq(SHOP_ID), eq(NOW), eq(NOW.minusSeconds(24 * 3600)))).thenReturn(1, 0);
        SyncJobFailedEvent event = new SyncJobFailedEvent(WORKSPACE_ID, SHOP_ID, 9L, "file", "order",
            "Thiếu cột Mã đơn hàng");

        notifier.onSyncFailed(event);
        notifier.onSyncFailed(event);

        ArgumentCaptor<MailMessage> sent = ArgumentCaptor.forClass(MailMessage.class);
        verify(mail, times(2)).send(sent.capture());
        MailMessage first = sent.getAllValues().get(0);
        assertEquals("owner@shop.vn", first.to());
        assertEquals("Gian hàng Shopee <Chính> chưa cập nhật được dữ liệu", first.subject());
        assertTrue(first.html().contains("Shopee &lt;Chính&gt;"));
        assertTrue(first.text().contains("nhập file đơn hàng"));
        assertTrue(first.text().contains("08:30 11/12/2026"));
        assertTrue(first.text().contains("Thiếu cột Mã đơn hàng"));
        assertTrue(first.text().contains("http://localhost:3000/stores"));
        assertEquals("partner@shop.vn", sent.getAllValues().get(1).to());
    }

    @Test
    void nothingIsSentWithoutAMailProvider() {
        when(mail.configured()).thenReturn(false);

        notifier.onSyncFailed(new SyncJobFailedEvent(WORKSPACE_ID, SHOP_ID, 9L, "api", "order", "Lỗi"));

        verify(shops, never()).claimSyncAlert(any(), any(), any());
        verify(mail, never()).send(any());
    }
}
