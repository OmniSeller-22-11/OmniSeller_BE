package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedProduct;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class ProductImportParser {

    static final String ITEM_ID = "itemId";
    static final String VARIANT_ID = "variantId";
    static final String SKU = "sku";
    static final String PARENT_SKU = "parentSku";
    static final String NAME = "name";
    static final String VARIANT_NAME = "variantName";
    static final String PRICE = "price";
    static final String STOCK = "stock";
    static final String CATEGORY = "category";

    private static final int MAX_SKU = 50;
    private static final int MAX_EXTERNAL_ID = 50;
    private static final int MAX_TEXT = 255;
    private static final String MISSING_COLUMNS = "Tệp thiếu cột bắt buộc: %s";
    private static final String MISSING_IDENTITY_COLUMN = "Tệp thiếu cột SKU hoặc Mã sản phẩm";
    private static final String NO_DATA = "Tệp không có dòng sản phẩm nào";
    private static final String MISSING_NAME = "Thiếu tên sản phẩm";
    private static final String INVALID_PRICE = "Giá '%s' không hợp lệ";
    private static final String INVALID_STOCK = "Tồn kho '%s' không hợp lệ";
    private static final String MISSING_SKU = "Thiếu SKU và mã sản phẩm";
    private static final String SKU_TOO_LONG = "SKU %s dài quá 50 ký tự";

    private final ImportMappingConfig.ReportMapping mapping;
    private final ImportValueParser values;
    private final int headerScanRows;
    private final int descriptionScanRows;
    private final int maxErrors;

    public ProductImportParser(ImportMappingProvider mappingProvider, SyncProperties properties) {
        ImportMappingConfig config = mappingProvider.config();
        this.mapping = mappingProvider.report(ImportReportType.PRODUCTS);
        this.values = new ImportValueParser(ZoneId.of(properties.fileImport().zone()), config.datePatterns());
        this.headerScanRows = config.headerScanRows();
        this.descriptionScanRows = config.descriptionScanRows();
        this.maxErrors = properties.fileImport().maxErrors();
    }

    public ResolvedHeader resolveHeader(ImportTable table) {
        ResolvedHeader header = ImportHeaderResolver.resolve(table, mapping, headerScanRows);
        if (!header.isComplete()) {
            throw new ImportFileException(MISSING_COLUMNS.formatted(String.join(", ", header.missingLabels())));
        }
        if (!header.has(SKU) && !header.has(PARENT_SKU) && !header.has(ITEM_ID)) {
            throw new ImportFileException(MISSING_IDENTITY_COLUMN);
        }
        return header;
    }

    public ProductImportBatch parse(ImportTable table) {
        ResolvedHeader header = resolveHeader(table);
        ImportErrors errors = new ImportErrors(maxErrors);
        Map<String, ImportedProduct> products = new LinkedHashMap<>();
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
            ProductRowResult result = readRow(row, header);
            if (result.error() != null) {
                errors.add(row.number(), result.error());
                failed++;
            } else {
                products.put(result.product().sku(), result.product());
            }
        }
        if (products.isEmpty() && failed == 0) {
            throw new ImportFileException(NO_DATA);
        }
        return new ProductImportBatch(List.copyOf(products.values()), errors.stored(), failed);
    }

    private ProductRowResult readRow(ImportRow row, ResolvedHeader header) {
        String name = ImportText.blankToNull(row.cell(header.column(NAME)).value());
        if (name == null) {
            return ProductRowResult.failure(MISSING_NAME);
        }
        ImportCell priceCell = row.cell(header.column(PRICE));
        Optional<Long> price = values.amount(priceCell).filter(value -> value >= 0);
        if (price.isEmpty()) {
            return ProductRowResult.failure(INVALID_PRICE.formatted(priceCell.value()));
        }
        ImportCell stockCell = row.cell(header.column(STOCK));
        Integer stock = null;
        if (header.has(STOCK) && !stockCell.isBlank()) {
            Optional<Integer> parsed = values.wholeNumber(stockCell).filter(value -> value >= 0);
            if (parsed.isEmpty()) {
                return ProductRowResult.failure(INVALID_STOCK.formatted(stockCell.value()));
            }
            stock = parsed.get();
        }
        String itemId = ImportText.blankToNull(row.cell(header.column(ITEM_ID)).value());
        String sku = resolveSku(row, header, itemId);
        if (sku == null) {
            return ProductRowResult.failure(MISSING_SKU);
        }
        if (sku.length() > MAX_SKU) {
            return ProductRowResult.failure(SKU_TOO_LONG.formatted(sku));
        }
        String variant = ImportText.blankToNull(row.cell(header.column(VARIANT_NAME)).value());
        String fullName = variant == null ? name : name + " - " + variant;
        return ProductRowResult.success(new ImportedProduct(
            sku,
            ImportText.truncate(fullName, MAX_TEXT),
            price.get(),
            stock,
            ImportText.truncate(itemId, MAX_EXTERNAL_ID),
            ImportText.truncate(ImportText.blankToNull(row.cell(header.column(CATEGORY)).value()), MAX_TEXT)
        ));
    }

    private String resolveSku(ImportRow row, ResolvedHeader header, String itemId) {
        String sku = ImportText.blankToNull(row.cell(header.column(SKU)).value());
        if (sku != null) {
            return sku;
        }
        String parentSku = ImportText.blankToNull(row.cell(header.column(PARENT_SKU)).value());
        String base = parentSku != null ? parentSku : itemId;
        if (base == null) {
            return null;
        }
        String variantId = ImportText.blankToNull(row.cell(header.column(VARIANT_ID)).value());
        return variantId == null ? base : base + "-" + variantId;
    }

    private boolean isDescription(ImportRow row, ResolvedHeader header) {
        ImportCell price = row.cell(header.column(PRICE));
        return !price.isBlank() && values.amount(price).isEmpty();
    }

    private record ProductRowResult(ImportedProduct product, String error) {

        static ProductRowResult success(ImportedProduct product) {
            return new ProductRowResult(product, null);
        }

        static ProductRowResult failure(String error) {
            return new ProductRowResult(null, error);
        }
    }
}
