package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.common.service.EntitlementService;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.shop.dto.request.ShopRequest;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShopServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    private final ShopRepository shopRepository = mock(ShopRepository.class);
    private final WorkspaceRepository workspaceRepository = mock(WorkspaceRepository.class);
    private final ShopServiceImpl service = new ShopServiceImpl(shopRepository, mock(EntitlementService.class),
        workspaceRepository, new PermissionEvaluatorImpl());

    @Test
    void newShopIsConnectedButNotSyncedUntilDataArrives() {
        Workspace workspace = new Workspace();
        workspace.setId(WORKSPACE_ID);
        when(workspaceRepository.findById(WORKSPACE_ID)).thenReturn(Optional.of(workspace));
        when(shopRepository.save(any(Shop.class))).thenAnswer(call -> call.getArgument(0));

        ShopResponse shop = service.connectShop(WORKSPACE_ID, new ShopRequest("shopee", "Shopee Chính", "123"));

        assertEquals("connected", shop.connectionStatus());
        assertNull(shop.lastSyncedAt());
    }

    @Test
    void reconnectKeepsTheLastRealSyncTime() {
        Workspace workspace = new Workspace();
        workspace.setId(WORKSPACE_ID);
        Shop shop = new Shop();
        shop.setId(UUID.randomUUID());
        shop.setWorkspace(workspace);
        shop.setChannel(Channel.SHOPEE);
        shop.setConnectionStatus(ConnectionStatus.NEEDS_RECONNECT);
        Instant synced = Instant.parse("2026-12-01T00:00:00Z");
        shop.setLastSyncedAt(synced);
        when(shopRepository.findById(shop.getId())).thenReturn(Optional.of(shop));
        when(shopRepository.save(any(Shop.class))).thenAnswer(call -> call.getArgument(0));

        ShopResponse response = service.reconnectShop(WORKSPACE_ID, shop.getId());

        assertEquals("connected", response.connectionStatus());
        assertEquals(synced, response.lastSyncedAt());
    }
}
