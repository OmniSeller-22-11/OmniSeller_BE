package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.common.event.WorkspaceDataChangedEvent;
import omniseller.omniseller_be.shop.connector.SyncJobDescriptor;
import omniseller.omniseller_be.shop.connector.SyncOutcome;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.entity.SyncJob;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.repository.SyncImportFileRepository;
import omniseller.omniseller_be.shop.repository.SyncJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SyncJobStateServiceImplTest {

    @Test
    void aFinishedImportAnnouncesNewDataForTheWorkspace() {
        SyncJobRepository jobs = mock(SyncJobRepository.class);
        ShopRepository shops = mock(ShopRepository.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        SyncJobStateServiceImpl service = new SyncJobStateServiceImpl(jobs, mock(SyncImportFileRepository.class), shops,
            events);
        UUID workspaceId = UUID.randomUUID();
        UUID shopId = UUID.randomUUID();
        SyncJob entity = new SyncJob();
        Shop shop = new Shop();
        when(jobs.findById(7L)).thenReturn(Optional.of(entity));
        when(shops.findById(shopId)).thenReturn(Optional.of(shop));

        service.complete(new SyncJobDescriptor(7L, workspaceId, shopId, Channel.SHOPEE, SyncJobType.ORDER,
            SyncSource.FILE, 1), new SyncOutcome(10, 10, 0, List.of(), null));

        verify(events).publishEvent(new WorkspaceDataChangedEvent(workspaceId, shopId));
        assertNotNull(shop.getLastSyncedAt());
    }
}
