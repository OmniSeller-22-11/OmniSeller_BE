package omniseller.omniseller_be.shop.importer;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class XlsxTableReaderTest {

    private static final String WORKBOOK = """
        <?xml version="1.0" encoding="UTF-8"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets><sheet name="Orders" sheetId="1" r:id="rId7"/></sheets>
        </workbook>
        """;
    private static final String RELS = """
        <?xml version="1.0" encoding="UTF-8"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId7" Type="worksheet" Target="worksheets/orders.xml"/>
        </Relationships>
        """;
    private static final String SHARED = """
        <?xml version="1.0" encoding="UTF-8"?>
        <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <si><t>Mã đơn hàng</t></si>
          <si><t>Ngày đặt hàng</t></si>
          <si><r><t>Tên </t></r><r><t>sản phẩm</t></r><rPh><t>phonetic</t></rPh></si>
          <si><t>Giá ưu đãi</t></si>
          <si><t>  2412010AAA </t></si>
        </sst>
        """;
    private static final String SHEET = """
        <?xml version="1.0" encoding="UTF-8"?>
        <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <sheetData>
            <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="C1" t="s"><v>2</v></c><c r="E1" t="s"><v>3</v></c></row>
            <row r="3"><c r="A3" t="s"><v>4</v></c><c r="B3"><v>45627.5</v></c><c r="C3" t="inlineStr"><is><t>Áo thun</t></is></c><c r="E3"><f>SUM(1,2)</f><v>150000</v></c></row>
          </sheetData>
        </worksheet>
        """;

    @Test
    void readsFirstSheetThroughRelationshipsWithSparseCells() throws IOException {
        ImportTable table = new XlsxTableReader(1_000, 10_000_000L).read(workbook(SHARED));

        assertThat(table.rows()).hasSize(2);
        ImportRow header = table.rows().get(0);
        assertThat(header.cell(2).value()).isEqualTo("Tên sản phẩm");
        assertThat(header.cell(3).isBlank()).isTrue();
        assertThat(header.cell(4).value()).isEqualTo("Giá ưu đãi");
        ImportRow data = table.rows().get(1);
        assertThat(data.number()).isEqualTo(3);
        assertThat(data.cell(0).value()).isEqualTo("2412010AAA");
        assertThat(data.cell(1)).isEqualTo(new ImportCell("45627.5", true));
        assertThat(data.cell(2)).isEqualTo(new ImportCell("Áo thun", false));
        assertThat(data.cell(4)).isEqualTo(new ImportCell("150000", true));
    }

    @Test
    void refusesDocumentTypeDeclarations() throws IOException {
        String hostile = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE sst [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>&xxe;</t></si></sst>
            """;

        assertThatThrownBy(() -> new XlsxTableReader(1_000, 10_000_000L).read(workbook(hostile)))
            .isInstanceOf(ImportFileException.class);
    }

    @Test
    void stopsWhenUncompressedContentExceedsLimit() throws IOException {
        assertThatThrownBy(() -> new XlsxTableReader(1_000, 200L).read(workbook(SHARED)))
            .isInstanceOf(ImportFileException.class)
            .hasMessageContaining("quá lớn");
    }

    @Test
    void mapsColumnLettersToIndexes() {
        assertThat(XlsxTableReader.columnIndex("A1")).isZero();
        assertThat(XlsxTableReader.columnIndex("Z9")).isEqualTo(25);
        assertThat(XlsxTableReader.columnIndex("AA10")).isEqualTo(26);
        assertThat(XlsxTableReader.columnIndex("AB2")).isEqualTo(27);
    }

    private static byte[] workbook(String sharedStrings) throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("xl/worksheets/orders.xml", SHEET);
        entries.put("xl/sharedStrings.xml", sharedStrings);
        entries.put("xl/workbook.xml", WORKBOOK);
        entries.put("xl/_rels/workbook.xml.rels", RELS);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue().strip().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }
}
