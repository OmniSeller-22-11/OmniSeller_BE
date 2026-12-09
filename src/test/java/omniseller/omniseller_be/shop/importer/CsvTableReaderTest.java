package omniseller.omniseller_be.shop.importer;

import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class CsvTableReaderTest {

    private final CsvTableReader reader = new CsvTableReader(1_000);

    @Test
    void readsUtf8BomSemicolonQuotedFieldsAndKeepsRecordNumbers() {
        String csv = "\uFEFFMã đơn hàng;Tên sản phẩm;Ghi chú\r\n"
            + "A1;\"Áo; thun\";\"dòng 1\ndòng 2\"\r\n"
            + "\r\n"
            + "A2;\"Quần \"\"jean\"\"\";\t ok \n";

        ImportTable table = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(table.rows()).hasSize(3);
        assertThat(values(table.rows().get(0))).containsExactly("Mã đơn hàng", "Tên sản phẩm", "Ghi chú");
        assertThat(values(table.rows().get(1))).containsExactly("A1", "Áo; thun", "dòng 1\ndòng 2");
        assertThat(table.rows().get(2).number()).isEqualTo(4);
        assertThat(values(table.rows().get(2))).containsExactly("A2", "Quần \"jean\"", "ok");
        assertThat(table.rows().get(1).cell(0).numeric()).isFalse();
    }

    @Test
    void readsUtf16LittleEndianTabSeparated() {
        byte[] body = "Order ID\tQuantity\n576\t3\n".getBytes(StandardCharsets.UTF_16LE);
        byte[] data = new byte[body.length + 2];
        data[0] = (byte) 0xFF;
        data[1] = (byte) 0xFE;
        System.arraycopy(body, 0, data, 2, body.length);

        ImportTable table = reader.read(data);

        assertThat(values(table.rows().get(1))).containsExactly("576", "3");
    }

    @Test
    void fallsBackToWindows1258WhenBytesAreNotUtf8() {
        assumeTrue(Charset.isSupported("windows-1258"));
        byte[] data = "Ma\u0303 đơn hàng,Giá\nA1,2\n".getBytes(Charset.forName("windows-1258"));

        ImportTable table = reader.read(data);

        assertThat(table.rows().get(0).cell(1).value()).isEqualTo("Giá");
        assertThat(ImportText.key(table.rows().get(0).cell(0).value())).isEqualTo(ImportText.key("Mã đơn hàng"));
    }

    @Test
    void rejectsUnclosedQuoteAndTooManyRows() {
        assertThatThrownBy(() -> reader.read("a,\"b\nc".getBytes(StandardCharsets.UTF_8)))
            .isInstanceOf(ImportFileException.class);
        assertThatThrownBy(() -> new CsvTableReader(2).read("a\nb\nc\n".getBytes(StandardCharsets.UTF_8)))
            .isInstanceOf(ImportFileException.class)
            .hasMessageContaining("2 dòng");
    }

    private static List<String> values(ImportRow row) {
        return row.cells().stream().map(ImportCell::value).toList();
    }
}
