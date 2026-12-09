package omniseller.omniseller_be.shop.connector;

import omniseller.omniseller_be.common.service.OrderImportService;
import omniseller.omniseller_be.common.service.ProductImportService;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.entity.SyncImportFile;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.importer.ImportFileException;
import omniseller.omniseller_be.shop.importer.ImportTable;
import omniseller.omniseller_be.shop.importer.OrderImportBatch;
import omniseller.omniseller_be.shop.importer.OrderImportParser;
import omniseller.omniseller_be.shop.importer.ProductImportBatch;
import omniseller.omniseller_be.shop.importer.ProductImportParser;
import omniseller.omniseller_be.shop.importer.TabularFileReader;
import omniseller.omniseller_be.shop.repository.SyncImportFileRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.ToIntFunction;

@Component
public class FileImportConnector implements ChannelConnector {

    private static final String FILE_NOT_FOUND = "Không tìm thấy tệp của lượt nhập này, hãy tải tệp lên lại";
    private static final String NOTHING_IMPORTED = "Không nhập được dòng nào, xem chi tiết lỗi từng dòng";

    private final SyncImportFileRepository importFileRepository;
    private final TabularFileReader tabularFileReader;
    private final OrderImportParser orderImportParser;
    private final ProductImportParser productImportParser;
    private final OrderImportService orderImportService;
    private final ProductImportService productImportService;
    private final int chunkSize;

    public FileImportConnector(SyncImportFileRepository importFileRepository,
                               TabularFileReader tabularFileReader,
                               OrderImportParser orderImportParser,
                               ProductImportParser productImportParser,
                               OrderImportService orderImportService,
                               ProductImportService productImportService,
                               SyncProperties properties) {
        this.importFileRepository = importFileRepository;
        this.tabularFileReader = tabularFileReader;
        this.orderImportParser = orderImportParser;
        this.productImportParser = productImportParser;
        this.orderImportService = orderImportService;
        this.productImportService = productImportService;
        this.chunkSize = properties.fileImport().chunkSize();
    }

    @Override
    public boolean supports(SyncSource source, Channel channel, SyncJobType jobType) {
        return source == SyncSource.FILE && (jobType == SyncJobType.ORDER || jobType == SyncJobType.PRODUCT);
    }

    @Override
    public SyncOutcome run(SyncJobContext context) {
        SyncImportFile file = importFileRepository.findByJobId(context.job().jobId())
            .orElseThrow(() -> new SyncPermanentException(FILE_NOT_FOUND, List.of(), 0));
        try {
            ImportTable table = tabularFileReader.read(file.getData());
            return switch (file.getReportType()) {
                case ORDERS -> importOrders(context, orderImportParser.parse(table));
                case PRODUCTS -> importProducts(context, productImportParser.parse(table));
            };
        } catch (ImportFileException ex) {
            throw new SyncPermanentException(ex.getMessage(), List.of(), 0);
        }
    }

    private SyncOutcome importOrders(SyncJobContext context, OrderImportBatch batch) {
        if (batch.orders().isEmpty()) {
            throw new SyncPermanentException(NOTHING_IMPORTED, batch.errors(), batch.failedOrders());
        }
        int processed = writeInChunks(context, batch.orders(), batch.failedOrders(),
            chunk -> orderImportService.upsertOrders(context.job().shopId(), chunk));
        return new SyncOutcome(batch.orders().size() + batch.failedOrders(), processed, batch.failedOrders(),
            batch.errors(), null);
    }

    private SyncOutcome importProducts(SyncJobContext context, ProductImportBatch batch) {
        if (batch.products().isEmpty()) {
            throw new SyncPermanentException(NOTHING_IMPORTED, batch.errors(), batch.failedRows());
        }
        int processed = writeInChunks(context, batch.products(), batch.failedRows(),
            chunk -> productImportService.upsertProducts(context.job().workspaceId(), context.job().shopId(), chunk));
        int listings = productImportService.countListings(context.job().shopId());
        return new SyncOutcome(batch.products().size() + batch.failedRows(), processed, batch.failedRows(),
            batch.errors(), listings);
    }

    private <T> int writeInChunks(SyncJobContext context, List<T> items, int failed, ToIntFunction<List<T>> writer) {
        int total = items.size() + failed;
        int processed = 0;
        context.progress().onProgress(total, processed, failed);
        for (int start = 0; start < items.size(); start += chunkSize) {
            List<T> chunk = items.subList(start, Math.min(items.size(), start + chunkSize));
            processed += writer.applyAsInt(chunk);
            context.progress().onProgress(total, processed, failed);
        }
        return processed;
    }
}
