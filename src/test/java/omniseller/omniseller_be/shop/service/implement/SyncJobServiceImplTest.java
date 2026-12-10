package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.shop.SyncTestFixtures;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.dto.response.SyncJobResponse;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.entity.SyncImportFile;
import omniseller.omniseller_be.shop.entity.SyncJob;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import omniseller.omniseller_be.shop.enums.SyncJobStatus;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.importer.AdsImportParser;
import omniseller.omniseller_be.shop.importer.ImportMappingProvider;
import omniseller.omniseller_be.shop.importer.OrderImportParser;
import omniseller.omniseller_be.shop.importer.ProductImportParser;
import omniseller.omniseller_be.shop.importer.TabularFileReader;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.repository.SyncImportFileRepository;
import omniseller.omniseller_be.shop.repository.SyncJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SyncJobServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final String ORDERS_CSV = String.join("\n",
        "Mã đơn hàng,Ngày đặt hàng,Trạng Thái Đơn Hàng,Giá ưu đãi,Số lượng",
        "A1,2024-12-01 10:00,Hoàn thành,150000,1");

    private SyncJobRepository syncJobRepository;
    private SyncImportFileRepository importFileRepository;
    private SyncJobServiceImpl service;

    @BeforeEach
    void setUp() {
        ShopRepository shopRepository = mock(ShopRepository.class);
        syncJobRepository = mock(SyncJobRepository.class);
        importFileRepository = mock(SyncImportFileRepository.class);
        SyncProperties properties = SyncTestFixtures.properties();
        ImportMappingProvider mapping = SyncTestFixtures.mappingProvider();
        Shop shop = new Shop();
        shop.setId(SHOP_ID);
        when(shopRepository.findByIdAndWorkspaceId(SHOP_ID, WORKSPACE_ID)).thenReturn(Optional.of(shop));
        when(syncJobRepository.save(any(SyncJob.class))).thenAnswer(invocation -> {
            SyncJob job = invocation.getArgument(0);
            job.setId(9L);
            return job;
        });
        service = new SyncJobServiceImpl(shopRepository, syncJobRepository, importFileRepository,
            new TabularFileReader(properties), new OrderImportParser(mapping, properties),
            new ProductImportParser(mapping, properties), new AdsImportParser(mapping, properties), properties);
    }

    @Test
    void queuesFileImportAndStoresTheUpload() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "C:\\exports\\Order.all.csv", "text/csv",
            ORDERS_CSV.getBytes(StandardCharsets.UTF_8));

        SyncJobResponse response = service.importFile(WORKSPACE_ID, SHOP_ID, "orders", file);

        assertThat(response.status()).isEqualTo("queued");
        assertThat(response.source()).isEqualTo("file");
        assertThat(response.jobType()).isEqualTo("order");
        ArgumentCaptor<SyncImportFile> stored = ArgumentCaptor.forClass(SyncImportFile.class);
        verify(importFileRepository).save(stored.capture());
        assertThat(stored.getValue().getFilename()).isEqualTo("Order.all.csv");
        assertThat(stored.getValue().getReportType()).isEqualTo(ImportReportType.ORDERS);
        assertThat(stored.getValue().getSizeBytes()).isEqualTo(file.getBytes().length);
    }

    @Test
    void rejectsFilesMissingRequiredColumnsBeforeQueueing() {
        MockMultipartFile file = new MockMultipartFile("file", "orders.csv", "text/csv",
            "Mã đơn hàng,Số lượng\nA1,1\n".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.importFile(WORKSPACE_ID, SHOP_ID, "orders", file))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("Ngày đặt hàng");
        verify(syncJobRepository, never()).save(any());
    }

    @Test
    void rejectsUnsupportedExtensionsAndReportTypes() {
        MockMultipartFile pdf = new MockMultipartFile("file", "orders.pdf", "application/pdf", new byte[]{1, 2});
        MockMultipartFile csv = new MockMultipartFile("file", "orders.csv", "text/csv",
            ORDERS_CSV.getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.importFile(WORKSPACE_ID, SHOP_ID, "orders", pdf))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("csv, xlsx");
        assertThatThrownBy(() -> service.importFile(WORKSPACE_ID, SHOP_ID, "ads", csv))
            .isInstanceOf(BadRequestException.class);
    }

    @Test
    void reusesActiveApiSyncInsteadOfQueueingDuplicates() {
        SyncJob active = new SyncJob();
        active.setId(5L);
        active.setJobType(SyncJobType.FULL);
        active.setSource(SyncSource.API);
        active.setStatus(SyncJobStatus.RUNNING);
        when(syncJobRepository.findFirstByShopIdAndSourceAndStatusInOrderByIdDesc(eq(SHOP_ID), eq(SyncSource.API), any()))
            .thenReturn(Optional.of(active));

        SyncJobResponse response = service.requestSync(WORKSPACE_ID, SHOP_ID);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.status()).isEqualTo("running");
        verify(syncJobRepository, never()).save(any());
    }
}
