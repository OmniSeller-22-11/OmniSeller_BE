package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.dto.response.SyncJobResponse;
import omniseller.omniseller_be.shop.dto.response.SyncRowErrorResponse;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.entity.SyncImportFile;
import omniseller.omniseller_be.shop.entity.SyncJob;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import omniseller.omniseller_be.shop.enums.SyncJobStatus;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.importer.AdsImportParser;
import omniseller.omniseller_be.shop.importer.ImportFileException;
import omniseller.omniseller_be.shop.importer.ImportRow;
import omniseller.omniseller_be.shop.importer.ImportTable;
import omniseller.omniseller_be.shop.importer.OrderImportParser;
import omniseller.omniseller_be.shop.importer.ProductImportParser;
import omniseller.omniseller_be.shop.importer.ResolvedHeader;
import omniseller.omniseller_be.shop.importer.TabularFileReader;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import omniseller.omniseller_be.shop.repository.SyncImportFileRepository;
import omniseller.omniseller_be.shop.repository.SyncJobRepository;
import omniseller.omniseller_be.shop.service.SyncJobService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class SyncJobServiceImpl implements SyncJobService {

    private static final Set<SyncJobStatus> ACTIVE_STATUSES =
        EnumSet.of(SyncJobStatus.QUEUED, SyncJobStatus.RUNNING, SyncJobStatus.RETRYING);
    private static final long BYTES_PER_MEGABYTE = 1_048_576L;
    private static final int MAX_FILENAME = 255;
    private static final int MAX_CONTENT_TYPE = 100;
    private static final String SHOP_NOT_FOUND = "Shop not found";
    private static final String JOB_NOT_FOUND = "Không tìm thấy lượt đồng bộ";
    private static final String INVALID_REPORT_TYPE = "Loại báo cáo phải là orders hoặc products";
    private static final String EMPTY_FILE = "Chưa chọn tệp để tải lên";
    private static final String TOO_LARGE = "Tệp vượt quá %d MB";
    private static final String INVALID_EXTENSION = "Chỉ nhận tệp %s xuất từ Seller Center";
    private static final String UNREADABLE = "Không đọc được tệp tải lên";
    private static final String NO_DATA_ROWS = "Tệp chỉ có dòng tiêu đề, chưa có dữ liệu";

    private final ShopRepository shopRepository;
    private final SyncJobRepository syncJobRepository;
    private final SyncImportFileRepository importFileRepository;
    private final TabularFileReader tabularFileReader;
    private final OrderImportParser orderImportParser;
    private final ProductImportParser productImportParser;
    private final AdsImportParser adsImportParser;
    private final SyncProperties properties;

    public SyncJobServiceImpl(ShopRepository shopRepository,
                              SyncJobRepository syncJobRepository,
                              SyncImportFileRepository importFileRepository,
                              TabularFileReader tabularFileReader,
                              OrderImportParser orderImportParser,
                              ProductImportParser productImportParser,
                              AdsImportParser adsImportParser,
                              SyncProperties properties) {
        this.shopRepository = shopRepository;
        this.syncJobRepository = syncJobRepository;
        this.importFileRepository = importFileRepository;
        this.tabularFileReader = tabularFileReader;
        this.orderImportParser = orderImportParser;
        this.productImportParser = productImportParser;
        this.adsImportParser = adsImportParser;
        this.properties = properties;
    }

    @Override
    @Transactional
    public SyncJobResponse requestSync(UUID workspaceId, UUID shopId) {
        Shop shop = findShop(workspaceId, shopId);
        SyncJob job = syncJobRepository
            .findFirstByShopIdAndSourceAndStatusInOrderByIdDesc(shopId, SyncSource.API, ACTIVE_STATUSES)
            .orElseGet(() -> syncJobRepository.save(newJob(shop, SyncJobType.FULL, SyncSource.API)));
        return toResponse(job);
    }

    @Override
    @Transactional
    public SyncJobResponse importFile(UUID workspaceId, UUID shopId, String reportType, MultipartFile file) {
        Shop shop = findShop(workspaceId, shopId);
        ImportReportType type = parseReportType(reportType);
        String filename = validateFile(file);
        byte[] data = readBytes(file);
        validateContent(type, data);

        SyncJob job = syncJobRepository.save(newJob(shop, jobType(type), SyncSource.FILE));

        SyncImportFile importFile = new SyncImportFile();
        importFile.setJob(job);
        importFile.setReportType(type);
        importFile.setFilename(filename);
        importFile.setContentType(truncate(file.getContentType(), MAX_CONTENT_TYPE));
        importFile.setSizeBytes(data.length);
        importFile.setData(data);
        importFile.setCreatedAt(Instant.now());
        importFileRepository.save(importFile);

        return toResponse(job);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SyncJobResponse> listJobs(UUID workspaceId, UUID shopId) {
        findShop(workspaceId, shopId);
        return syncJobRepository
            .findByShopIdOrderByIdDesc(shopId, PageRequest.of(0, properties.worker().historySize()))
            .stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SyncJobResponse getJob(UUID workspaceId, UUID shopId, Long jobId) {
        findShop(workspaceId, shopId);
        return syncJobRepository.findByIdAndShopId(jobId, shopId)
            .map(this::toResponse)
            .orElseThrow(() -> new NotFoundException(JOB_NOT_FOUND));
    }

    private Shop findShop(UUID workspaceId, UUID shopId) {
        return shopRepository.findByIdAndWorkspaceId(shopId, workspaceId)
            .orElseThrow(() -> new NotFoundException(SHOP_NOT_FOUND));
    }

    private static SyncJobType jobType(ImportReportType type) {
        return switch (type) {
            case ORDERS -> SyncJobType.ORDER;
            case PRODUCTS -> SyncJobType.PRODUCT;
            case ADS -> SyncJobType.ADS;
        };
    }

    private ImportReportType parseReportType(String reportType) {
        if (reportType != null) {
            for (ImportReportType type : ImportReportType.values()) {
                if (type.toJson().equalsIgnoreCase(reportType.strip())) {
                    return type;
                }
            }
        }
        throw new BadRequestException(INVALID_REPORT_TYPE);
    }

    private String validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException(EMPTY_FILE);
        }
        long maxBytes = properties.fileImport().maxBytes();
        if (file.getSize() > maxBytes) {
            throw new BadRequestException(TOO_LARGE.formatted(maxBytes / BYTES_PER_MEGABYTE));
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String filename = original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        List<String> allowed = properties.fileImport().allowedExtensions();
        if (!allowed.contains(extension)) {
            throw new BadRequestException(INVALID_EXTENSION.formatted(String.join(", ", allowed)));
        }
        return truncate(filename, MAX_FILENAME);
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException(UNREADABLE);
        }
    }

    private void validateContent(ImportReportType type, byte[] data) {
        try {
            ImportTable table = tabularFileReader.read(data);
            ResolvedHeader header = switch (type) {
                case ORDERS -> orderImportParser.resolveHeader(table);
                case PRODUCTS -> productImportParser.resolveHeader(table);
                case ADS -> adsImportParser.resolveHeader(table);
            };
            List<ImportRow> rows = table.rows();
            boolean hasData = rows.subList(header.headerPosition() + 1, rows.size()).stream()
                .anyMatch(row -> !row.isBlank());
            if (!hasData) {
                throw new BadRequestException(NO_DATA_ROWS);
            }
        } catch (ImportFileException ex) {
            throw new BadRequestException(ex.getMessage());
        }
    }

    private SyncJob newJob(Shop shop, SyncJobType type, SyncSource source) {
        Instant now = Instant.now();
        SyncJob job = new SyncJob();
        job.setShop(shop);
        job.setJobType(type);
        job.setSource(source);
        job.setStatus(SyncJobStatus.QUEUED);
        job.setAttempts(0);
        job.setProcessedItems(0);
        job.setFailedItems(0);
        job.setErrorDetails(new ArrayList<>());
        job.setQueuedAt(now);
        job.setNextRunAt(now);
        return job;
    }

    private SyncJobResponse toResponse(SyncJob job) {
        return new SyncJobResponse(
            job.getId(),
            job.getJobType().toJson(),
            job.getSource().toJson(),
            job.getStatus().toJson(),
            valueOrZero(job.getTotalItems()),
            valueOrZero(job.getProcessedItems()),
            valueOrZero(job.getFailedItems()),
            valueOrZero(job.getAttempts()),
            job.getErrorMessage(),
            toErrors(job.getErrorDetails()),
            job.getQueuedAt(),
            job.getStartedAt(),
            job.getFinishedAt(),
            job.getStatus() == SyncJobStatus.RETRYING ? job.getNextRunAt() : null
        );
    }

    private static List<SyncRowErrorResponse> toErrors(List<Map<String, Object>> details) {
        if (details == null) {
            return List.of();
        }
        return details.stream()
            .map(detail -> new SyncRowErrorResponse(
                detail.get("row") instanceof Number number ? number.intValue() : null,
                detail.get("message") == null ? "" : detail.get("message").toString()))
            .toList();
    }

    private static int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
