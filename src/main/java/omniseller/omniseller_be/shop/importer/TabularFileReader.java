package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.shop.config.SyncProperties;
import org.springframework.stereotype.Component;

@Component
public class TabularFileReader {

    private static final int ZIP_SIGNATURE_FIRST = 0x50;
    private static final int ZIP_SIGNATURE_SECOND = 0x4B;
    private static final String EMPTY_FILE = "Tệp rỗng, hãy chọn lại tệp xuất từ Seller Center";

    private final SyncProperties.FileImport settings;

    public TabularFileReader(SyncProperties properties) {
        this.settings = properties.fileImport();
    }

    public ImportTable read(byte[] data) {
        if (data == null || data.length == 0) {
            throw new ImportFileException(EMPTY_FILE);
        }
        if (isZip(data)) {
            return new XlsxTableReader(settings.maxRows(), settings.maxUncompressedBytes()).read(data);
        }
        return new CsvTableReader(settings.maxRows()).read(data);
    }

    private static boolean isZip(byte[] data) {
        return data.length > 1 && (data[0] & 0xFF) == ZIP_SIGNATURE_FIRST && (data[1] & 0xFF) == ZIP_SIGNATURE_SECOND;
    }
}
