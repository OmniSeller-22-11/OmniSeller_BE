package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedAdStat;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class AdsImportParser {

    static final String DATE = "date";
    static final String CAMPAIGN_ID = "campaignId";
    static final String CAMPAIGN_NAME = "campaignName";
    static final String SPEND = "spend";
    static final String GMV = "gmv";
    static final String ORDERS = "orders";
    static final String IMPRESSIONS = "impressions";
    static final String CLICKS = "clicks";

    private static final int MAX_EXTERNAL_ID = 100;
    private static final int MAX_NAME = 200;
    private static final String MISSING_COLUMNS = "Tệp thiếu cột bắt buộc: %s";
    private static final String NO_DATA = "Tệp không có dòng quảng cáo nào";
    private static final String MISSING_NAME = "Thiếu tên chiến dịch";
    private static final String INVALID_DATE = "Ngày '%s' không đúng định dạng";
    private static final String INVALID_AMOUNT = "%s '%s' không hợp lệ";
    private static final String LABEL_SPEND = "Chi phí";
    private static final String LABEL_GMV = "Doanh thu";
    private static final String LABEL_ORDERS = "Số đơn";
    private static final String LABEL_IMPRESSIONS = "Lượt hiển thị";
    private static final String LABEL_CLICKS = "Lượt click";

    private final ImportMappingConfig.ReportMapping mapping;
    private final ImportValueParser values;
    private final ZoneId zone;
    private final int headerScanRows;
    private final int descriptionScanRows;
    private final int maxErrors;

    public AdsImportParser(ImportMappingProvider mappingProvider, SyncProperties properties) {
        ImportMappingConfig config = mappingProvider.config();
        this.mapping = mappingProvider.report(ImportReportType.ADS);
        this.zone = ZoneId.of(properties.fileImport().zone());
        this.values = new ImportValueParser(zone, config.datePatterns());
        this.headerScanRows = config.headerScanRows();
        this.descriptionScanRows = config.descriptionScanRows();
        this.maxErrors = properties.fileImport().maxErrors();
    }

    public ResolvedHeader resolveHeader(ImportTable table) {
        ResolvedHeader header = ImportHeaderResolver.resolve(table, mapping, headerScanRows);
        if (!header.isComplete()) {
            throw new ImportFileException(MISSING_COLUMNS.formatted(String.join(", ", header.missingLabels())));
        }
        return header;
    }

    public AdsImportBatch parse(ImportTable table) {
        ResolvedHeader header = resolveHeader(table);
        ImportErrors errors = new ImportErrors(maxErrors);
        Map<String, ImportedAdStat> stats = new LinkedHashMap<>();
        int failed = 0;
        boolean seenData = false;
        List<ImportRow> rows = table.rows();
        for (int position = header.headerPosition() + 1; position < rows.size(); position++) {
            ImportRow row = rows.get(position);
            if (row.isBlank()) {
                continue;
            }
            if (!seenData && position - header.headerPosition() <= descriptionScanRows && isDescription(row, header)) {
                continue;
            }
            seenData = true;
            RowResult result = readRow(row, header);
            if (result.error() != null) {
                errors.add(row.number(), result.error());
                failed++;
                continue;
            }
            ImportedAdStat stat = result.stat();
            String key = (stat.externalCampaignId() == null ? "name:" + ImportText.fold(stat.campaignName())
                : "id:" + stat.externalCampaignId()) + "|" + stat.date();
            stats.merge(key, stat, AdsImportParser::sum);
        }
        if (stats.isEmpty() && failed == 0) {
            throw new ImportFileException(NO_DATA);
        }
        return new AdsImportBatch(List.copyOf(stats.values()), errors.stored(), failed);
    }

    private RowResult readRow(ImportRow row, ResolvedHeader header) {
        String name = ImportText.blankToNull(row.cell(header.column(CAMPAIGN_NAME)).value());
        if (name == null) {
            return RowResult.failure(MISSING_NAME);
        }
        ImportCell dateCell = row.cell(header.column(DATE));
        Optional<LocalDate> date = values.instant(dateCell).map(instant -> LocalDate.ofInstant(instant, zone));
        if (date.isEmpty()) {
            return RowResult.failure(INVALID_DATE.formatted(dateCell.value()));
        }
        ImportCell spendCell = row.cell(header.column(SPEND));
        Optional<Long> spend = values.amount(spendCell).filter(value -> value >= 0);
        if (spend.isEmpty()) {
            return RowResult.failure(INVALID_AMOUNT.formatted(LABEL_SPEND, spendCell.value()));
        }
        ImportCell gmvCell = row.cell(header.column(GMV));
        Optional<Long> gmv = gmvCell.isBlank() ? Optional.of(0L) : values.amount(gmvCell).filter(value -> value >= 0);
        if (gmv.isEmpty()) {
            return RowResult.failure(INVALID_AMOUNT.formatted(LABEL_GMV, gmvCell.value()));
        }
        Count orders = count(row, header, ORDERS);
        if (!orders.valid()) {
            return RowResult.failure(INVALID_AMOUNT.formatted(LABEL_ORDERS, row.cell(header.column(ORDERS)).value()));
        }
        Count impressions = count(row, header, IMPRESSIONS);
        if (!impressions.valid()) {
            return RowResult.failure(INVALID_AMOUNT.formatted(LABEL_IMPRESSIONS,
                row.cell(header.column(IMPRESSIONS)).value()));
        }
        Count clicks = count(row, header, CLICKS);
        if (!clicks.valid()) {
            return RowResult.failure(INVALID_AMOUNT.formatted(LABEL_CLICKS, row.cell(header.column(CLICKS)).value()));
        }
        String externalId = ImportText.truncate(ImportText.blankToNull(row.cell(header.column(CAMPAIGN_ID)).value()),
            MAX_EXTERNAL_ID);
        return RowResult.success(new ImportedAdStat(row.number(), date.get(), externalId,
            ImportText.truncate(name, MAX_NAME), spend.get(), gmv.get(),
            orders.value() == null ? 0 : orders.value().intValue(), impressions.value(), clicks.value()));
    }

    private Count count(ImportRow row, ResolvedHeader header, String field) {
        if (!header.has(field)) {
            return Count.EMPTY;
        }
        ImportCell cell = row.cell(header.column(field));
        if (cell.isBlank()) {
            return Count.EMPTY;
        }
        return values.wholeNumber(cell)
            .filter(value -> value >= 0)
            .map(value -> new Count(value.longValue(), true))
            .orElse(Count.INVALID);
    }

    private boolean isDescription(ImportRow row, ResolvedHeader header) {
        ImportCell spend = row.cell(header.column(SPEND));
        return !spend.isBlank() && values.amount(spend).isEmpty();
    }

    private static ImportedAdStat sum(ImportedAdStat first, ImportedAdStat second) {
        return new ImportedAdStat(first.rowNumber(), first.date(), first.externalCampaignId(), first.campaignName(),
            first.spend() + second.spend(), first.gmv() + second.gmv(), first.orders() + second.orders(),
            add(first.impressions(), second.impressions()), add(first.clicks(), second.clicks()));
    }

    private static Long add(Long first, Long second) {
        if (first == null) {
            return second;
        }
        return second == null ? first : first + second;
    }

    private record Count(Long value, boolean valid) {

        static final Count EMPTY = new Count(null, true);
        static final Count INVALID = new Count(null, false);
    }

    private record RowResult(ImportedAdStat stat, String error) {

        static RowResult success(ImportedAdStat stat) {
            return new RowResult(stat, null);
        }

        static RowResult failure(String error) {
            return new RowResult(null, error);
        }
    }
}
