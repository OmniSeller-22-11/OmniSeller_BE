package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedProduct;
import omniseller.omniseller_be.shop.SyncTestFixtures;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductImportParserTest {

    private final ProductImportParser parser =
        new ProductImportParser(SyncTestFixtures.mappingProvider(), SyncTestFixtures.properties());

    @Test
    void findsHeaderBelowTemplateRowsAndBuildsVariantSkus() {
        String csv = String.join("\n",
            "et_title_product_id,et_title_product_name,et_title_variation_id,et_title_variation_name,et_title_parent_sku,et_title_variation_sku,et_title_variation_price,et_title_variation_stock",
            "Mã sản phẩm,Tên sản phẩm,Mã phân loại,Tên phân loại,SKU sản phẩm,SKU,Giá,Kho hàng",
            "Bắt buộc,Bắt buộc,,,,,Bắt buộc,",
            "1001,Áo thun,5001,Size L,AO-01,AO-01-L,150.000,12",
            "1001,Áo thun,5002,Size M,AO-01,,150.000,0",
            "1002,Quần jean,,,,,250000,",
            "1003,,,,,,100000,1",
            "1004,Mũ,,,MU-01,,abc,1");

        ProductImportBatch batch = parser.parse(new CsvTableReader(1_000).read(csv.getBytes(StandardCharsets.UTF_8)));

        assertThat(batch.products()).containsExactly(
            new ImportedProduct("AO-01-L", "Áo thun - Size L", 150_000L, 12, "1001", null),
            new ImportedProduct("AO-01-5002", "Áo thun - Size M", 150_000L, 0, "1001", null),
            new ImportedProduct("1002", "Quần jean", 250_000L, null, "1002", null));
        assertThat(batch.failedRows()).isEqualTo(2);
        assertThat(batch.errors()).extracting(SyncRowError::row).containsExactly(7, 8);
        assertThat(batch.errors().get(0).message()).isEqualTo("Thiếu tên sản phẩm");
        assertThat(batch.errors().get(1).message()).contains("'abc'");
    }

    @Test
    void requiresAnIdentityColumn() {
        String csv = "Tên sản phẩm,Giá\nÁo,1000\n";

        assertThatThrownBy(() -> parser.parse(new CsvTableReader(100).read(csv.getBytes(StandardCharsets.UTF_8))))
            .isInstanceOf(ImportFileException.class)
            .hasMessageContaining("SKU");
    }
}
