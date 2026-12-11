package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedOrder;
import omniseller.omniseller_be.common.dto.ImportedOrderLine;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class OrderImportParser {

    static final String ORDER_ID = "orderId";
    static final String ORDERED_AT = "orderedAt";
    static final String STATUS = "status";
    static final String SKU = "sku";
    static final String PARENT_SKU = "parentSku";
    static final String ITEM_ID = "itemId";
    static final String PRODUCT_NAME = "productName";
    static final String VARIANT_NAME = "variantName";
    static final String QUANTITY = "quantity";
    static final String UNIT_PRICE = "unitPrice";
    static final String LINE_SUBTOTAL = "lineSubtotal";

    private static final int MAX_EXTERNAL_ID = 50;
    private static final int MAX_PRODUCT_NAME = 255;
    private static final String MISSING_COLUMNS = "Tệp thiếu cột bắt buộc: %s";
    private static final String MISSING_PRICE_COLUMN = "Tệp thiếu cột giá: cần Giá ưu đãi hoặc Tổng giá bán (sản phẩm)";
    private static final String NO_DATA = "Tệp không có dòng đơn hàng nào";
    private static final String MISSING_ORDER_ID = "Thiếu mã đơn hàng";
    private static final String SCIENTIFIC_ORDER_ID =
        "Mã đơn %s đã bị Excel đổi sang dạng số khoa học, hãy dùng tệp xuất gốc từ Seller Center";
    private static final String ORDER_ID_TOO_LONG = "Mã đơn %s dài quá 50 ký tự";
    private static final String INVALID_DATE = "Ngày đặt hàng '%s' không đúng định dạng";
    private static final String UNKNOWN_STATUS = "Không nhận ra trạng thái đơn '%s'";
    private static final String INVALID_QUANTITY = "Số lượng '%s' không hợp lệ";
    private static final String INVALID_PRICE = "Giá bán '%s' không hợp lệ";
    private static final String MISSING_PRICE = "Thiếu giá bán của sản phẩm";

    private final ImportMappingConfig.ReportMapping mapping;
    private final ImportValueParser values;
    private final StatusMatcher statusMatcher;
    private final int headerScanRows;
    private final int descriptionScanRows;
    private final int maxErrors;

    public OrderImportParser(ImportMappingProvider mappingProvider, SyncProperties properties) {
        ImportMappingConfig config = mappingProvider.config();
        this.mapping = mappingProvider.report(ImportReportType.ORDERS);
        this.values = new ImportValueParser(ZoneId.of(properties.fileImport().zone()), config.datePatterns());
        this.statusMatcher = new StatusMatcher(mapping.statuses());
        this.headerScanRows = config.headerScanRows();
        this.descriptionScanRows = config.descriptionScanRows();
        this.maxErrors = properties.fileImport().maxErrors();
    }

    public ResolvedHeader resolveHeader(ImportTable table) {
        ResolvedHeader header = ImportHeaderResolver.resolve(table, mapping, headerScanRows);
        if (!header.isComplete()) {
            throw new ImportFileException(MISSING_COLUMNS.formatted(String.join(", ", header.missingLabels())));
        }
        if (!header.has(UNIT_PRICE) && !header.has(LINE_SUBTOTAL)) {
            throw new ImportFileException(MISSING_PRICE_COLUMN);
        }
        return header;
    }

    public OrderImportBatch parse(ImportTable table) {
        ResolvedHeader header = resolveHeader(table);
        ImportErrors errors = new ImportErrors(maxErrors);
        Map<String, OrderDraft> drafts = new LinkedHashMap<>();
        Set<String> rejected = new HashSet<>();
        int rowsWithoutId = 0;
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
            String orderId = row.cell(header.column(ORDER_ID)).value().strip();
            if (orderId.isEmpty()) {
                errors.add(row.number(), MISSING_ORDER_ID);
                rowsWithoutId++;
                continue;
            }
            if (rejected.contains(orderId)) {
                continue;
            }
            Optional<String> problem = readLine(row, header, orderId, drafts);
            if (problem.isPresent()) {
                errors.add(row.number(), problem.get());
                rejected.add(orderId);
                drafts.remove(orderId);
            }
        }
        if (drafts.isEmpty() && rejected.isEmpty() && rowsWithoutId == 0) {
            throw new ImportFileException(NO_DATA);
        }
        List<ImportedOrder> orders = drafts.entrySet().stream()
            .map(entry -> entry.getValue().toOrder(entry.getKey()))
            .toList();
        return new OrderImportBatch(orders, errors.stored(), rejected.size() + rowsWithoutId);
    }

    private Optional<String> readLine(ImportRow row, ResolvedHeader header, String orderId,
                                      Map<String, OrderDraft> drafts) {
        if (values.looksLikeScientificId(orderId)) {
            return Optional.of(SCIENTIFIC_ORDER_ID.formatted(orderId));
        }
        if (orderId.length() > MAX_EXTERNAL_ID) {
            return Optional.of(ORDER_ID_TOO_LONG.formatted(orderId));
        }
        ImportCell dateCell = row.cell(header.column(ORDERED_AT));
        Optional<Instant> orderedAt = values.instant(dateCell);
        if (orderedAt.isEmpty()) {
            return Optional.of(INVALID_DATE.formatted(dateCell.value()));
        }
        ImportCell statusCell = row.cell(header.column(STATUS));
        Optional<String> status = statusMatcher.match(statusCell.value());
        if (status.isEmpty()) {
            return Optional.of(UNKNOWN_STATUS.formatted(statusCell.value()));
        }
        ImportCell quantityCell = row.cell(header.column(QUANTITY));
        Optional<Integer> quantity = values.wholeNumber(quantityCell)
            .filter(value -> value >= 1 && value <= Short.MAX_VALUE);
        if (quantity.isEmpty()) {
            return Optional.of(INVALID_QUANTITY.formatted(quantityCell.value()));
        }
        Optional<Long> unitPrice;
        ImportCell unitCell = row.cell(header.column(UNIT_PRICE));
        ImportCell subtotalCell = row.cell(header.column(LINE_SUBTOTAL));
        if (header.has(UNIT_PRICE) && !unitCell.isBlank()) {
            unitPrice = values.amount(unitCell).filter(value -> value >= 0);
            if (unitPrice.isEmpty()) {
                return Optional.of(INVALID_PRICE.formatted(unitCell.value()));
            }
        } else if (header.has(LINE_SUBTOTAL) && !subtotalCell.isBlank()) {
            int units = quantity.get();
            unitPrice = values.decimal(subtotalCell)
                .filter(value -> value.signum() >= 0)
                .map(value -> value.divide(BigDecimal.valueOf(units), 0, RoundingMode.HALF_UP)
                    .longValue());
            if (unitPrice.isEmpty()) {
                return Optional.of(INVALID_PRICE.formatted(subtotalCell.value()));
            }
        } else {
            return Optional.of(MISSING_PRICE);
        }
        String sku = ImportText.blankToNull(row.cell(header.column(SKU)).value());
        if (sku == null) {
            sku = ImportText.blankToNull(row.cell(header.column(PARENT_SKU)).value());
        }
        ImportedOrderLine line = new ImportedOrderLine(
            ImportText.truncate(ImportText.blankToNull(row.cell(header.column(ITEM_ID)).value()), MAX_EXTERNAL_ID),
            ImportText.truncate(sku, MAX_EXTERNAL_ID),
            ImportText.truncate(productName(row, header), MAX_PRODUCT_NAME),
            quantity.get(),
            unitPrice.get()
        );
        drafts.computeIfAbsent(orderId, key -> new OrderDraft(orderedAt.get(), status.get())).lines().add(line);
        return Optional.empty();
    }

    private String productName(ImportRow row, ResolvedHeader header) {
        String name = ImportText.blankToNull(row.cell(header.column(PRODUCT_NAME)).value());
        String variant = ImportText.blankToNull(row.cell(header.column(VARIANT_NAME)).value());
        if (name == null) {
            return variant;
        }
        return variant == null ? name : name + " - " + variant;
    }

    private boolean isDescription(ImportRow row, ResolvedHeader header) {
        ImportCell quantity = row.cell(header.column(QUANTITY));
        return !quantity.isBlank() && values.wholeNumber(quantity).isEmpty();
    }

    private record OrderDraft(Instant orderedAt, String status, List<ImportedOrderLine> lines) {

        OrderDraft(Instant orderedAt, String status) {
            this(orderedAt, status, new ArrayList<>());
        }

        ImportedOrder toOrder(String externalOrderId) {
            long total = lines.stream().mapToLong(line -> line.unitPrice() * line.quantity()).sum();
            int units = lines.stream().mapToInt(ImportedOrderLine::quantity).sum();
            return new ImportedOrder(externalOrderId, status, orderedAt, total, Math.min(units, Short.MAX_VALUE),
                List.copyOf(lines));
        }
    }
}
