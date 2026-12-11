package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.AdsImportResult;
import omniseller.omniseller_be.common.dto.ImportedAdStat;
import omniseller.omniseller_be.common.service.AdsImportService;
import omniseller.omniseller_be.common.service.OrderImportService;
import omniseller.omniseller_be.common.service.ProductImportService;
import omniseller.omniseller_be.shop.SyncTestFixtures;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.connector.FileImportConnector;
import omniseller.omniseller_be.shop.connector.SyncJobContext;
import omniseller.omniseller_be.shop.connector.SyncJobDescriptor;
import omniseller.omniseller_be.shop.connector.SyncOutcome;
import omniseller.omniseller_be.shop.connector.SyncPermanentException;
import omniseller.omniseller_be.shop.entity.SyncImportFile;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.repository.SyncImportFileRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FileImportConnectorTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();

    private final SyncImportFileRepository files = mock(SyncImportFileRepository.class);
    private final OrderImportService orders = mock(OrderImportService.class);
    private final ProductImportService products = mock(ProductImportService.class);
    private final AdsImportService ads = mock(AdsImportService.class);
    private final SyncProperties properties = SyncTestFixtures.properties();
    private final FileImportConnector connector = new FileImportConnector(files, new TabularFileReader(properties),
        new OrderImportParser(SyncTestFixtures.mappingProvider(), properties),
        new ProductImportParser(SyncTestFixtures.mappingProvider(), properties),
        new AdsImportParser(SyncTestFixtures.mappingProvider(), properties), orders, products, ads, properties);

    @Test
    void supportsOnlyFileJobsForOrdersAndProducts() {
        assertThat(connector.supports(SyncSource.FILE, Channel.SHOPEE, SyncJobType.ORDER)).isTrue();
        assertThat(connector.supports(SyncSource.FILE, Channel.TIKTOK_SHOP, SyncJobType.PRODUCT)).isTrue();
        assertThat(connector.supports(SyncSource.API, Channel.SHOPEE, SyncJobType.ORDER)).isFalse();
        assertThat(connector.supports(SyncSource.FILE, Channel.SHOPEE, SyncJobType.FULL)).isFalse();
    }

    @Test
    void writesOrdersInChunksAndReportsProgress() {
        String csv = String.join("\n",
            "Mã đơn hàng,Ngày đặt hàng,Trạng Thái Đơn Hàng,Giá ưu đãi,Số lượng",
            "A1,2024-12-01 10:00,Hoàn thành,100000,1",
            "A2,2024-12-01 11:00,Hoàn thành,100000,1",
            "A3,2024-12-01 12:00,Đã hủy,100000,1",
            "A4,sai ngày,Hoàn thành,100000,1");
        when(files.findByJobId(1L)).thenReturn(Optional.of(file(ImportReportType.ORDERS, csv)));
        when(orders.upsertOrders(eq(SHOP_ID), any())).thenAnswer(invocation -> invocation.getArgument(1, List.class).size());
        List<int[]> progress = new ArrayList<>();

        SyncOutcome outcome = connector.run(context(SyncJobType.ORDER, progress));

        verify(orders, times(2)).upsertOrders(eq(SHOP_ID), any());
        assertThat(outcome.total()).isEqualTo(4);
        assertThat(outcome.processed()).isEqualTo(3);
        assertThat(outcome.failed()).isEqualTo(1);
        assertThat(outcome.errors()).extracting(SyncRowError::row).containsExactly(5);
        assertThat(progress).extracting(values -> values[1]).containsExactly(0, 2, 3);
    }

    @Test
    void updatesShopProductCountAfterProductImport() {
        String csv = "SKU,Tên sản phẩm,Giá,Kho hàng\nAO-01,Áo,150000,5\n";
        when(files.findByJobId(1L)).thenReturn(Optional.of(file(ImportReportType.PRODUCTS, csv)));
        when(products.upsertProducts(eq(WORKSPACE_ID), eq(SHOP_ID), any())).thenReturn(1);
        when(products.countListings(SHOP_ID)).thenReturn(37);

        SyncOutcome outcome = connector.run(context(SyncJobType.PRODUCT, new ArrayList<>()));

        assertThat(outcome.processed()).isEqualTo(1);
        assertThat(outcome.shopProductCount()).isEqualTo(37);
    }

    @Test
    void failsPermanentlyWhenEveryRowIsInvalidOrFileIsGone() {
        String csv = "Mã đơn hàng,Ngày đặt hàng,Trạng Thái Đơn Hàng,Giá ưu đãi,Số lượng\nA1,sai,Hoàn thành,1000,1\n";
        when(files.findByJobId(1L)).thenReturn(Optional.of(file(ImportReportType.ORDERS, csv)));

        assertThatThrownBy(() -> connector.run(context(SyncJobType.ORDER, new ArrayList<>())))
            .isInstanceOf(SyncPermanentException.class)
            .satisfies(ex -> assertThat(((SyncPermanentException) ex).failedItems()).isEqualTo(1));

        when(files.findByJobId(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> connector.run(context(SyncJobType.ORDER, new ArrayList<>())))
            .isInstanceOf(SyncPermanentException.class)
            .hasMessageContaining("tải tệp lên lại");
    }

    @Test
    void importsAdsReportSummingRowsPerCampaignAndDayAndReportsUnknownCampaigns() {
        String csv = String.join("\n",
            "Ngày,Tên chiến dịch,Chi phí,Doanh thu,Lượt chuyển đổi",
            "2026-12-01,Bình giữ nhiệt GMV Max,100.000,450.000,3",
            "2026-12-01,Bình giữ nhiệt GMV Max,50.000,150.000,1",
            "2026-12-02,Bình giữ nhiệt GMV Max,120.000,360.000,2",
            "2026-12-02,Chiến dịch lạ,80.000,0,0",
            "sai ngày,Bình giữ nhiệt GMV Max,10.000,0,0");
        when(files.findByJobId(1L)).thenReturn(Optional.of(file(ImportReportType.ADS, csv)));
        when(ads.upsertDailyStats(eq(SHOP_ID), any())).thenAnswer(invocation -> {
            List<ImportedAdStat> stats = invocation.getArgument(1);
            List<ImportedAdStat> unknown = stats.stream().filter(stat -> stat.campaignName().equals("Chiến dịch lạ")).toList();
            return new AdsImportResult(stats.size() - unknown.size(), unknown);
        });

        SyncOutcome outcome = connector.run(context(SyncJobType.ADS, new ArrayList<>()));

        ArgumentCaptor<List<ImportedAdStat>> written = ArgumentCaptor.captor();
        verify(ads, atLeastOnce()).upsertDailyStats(eq(SHOP_ID), written.capture());
        assertThat(written.getAllValues().stream().flatMap(List::stream).toList()).extracting(ImportedAdStat::date, ImportedAdStat::spend, ImportedAdStat::gmv,
                ImportedAdStat::orders)
            .containsExactly(
                tuple(LocalDate.of(2026, 12, 1), 150_000L, 600_000L, 4),
                tuple(LocalDate.of(2026, 12, 2), 120_000L, 360_000L, 2),
                tuple(LocalDate.of(2026, 12, 2), 80_000L, 0L, 0));
        assertThat(outcome.processed()).isEqualTo(2);
        assertThat(outcome.failed()).isEqualTo(2);
        assertThat(outcome.errors()).extracting(SyncRowError::message)
            .anyMatch(message -> message.contains("Chiến dịch lạ"))
            .anyMatch(message -> message.contains("sai ngày"));
        assertThat(connector.supports(SyncSource.FILE, Channel.SHOPEE, SyncJobType.ADS)).isTrue();
    }

    private static SyncJobContext context(SyncJobType type, List<int[]> progress) {
        SyncJobDescriptor job = new SyncJobDescriptor(1L, WORKSPACE_ID, SHOP_ID, Channel.SHOPEE, type,
            SyncSource.FILE, 1);
        return new SyncJobContext(job, (total, processed, failed) -> progress.add(new int[]{total, processed, failed}));
    }

    private static SyncImportFile file(ImportReportType type, String csv) {
        SyncImportFile file = new SyncImportFile();
        file.setReportType(type);
        file.setFilename("export.csv");
        file.setData(csv.getBytes(StandardCharsets.UTF_8));
        return file;
    }
}
