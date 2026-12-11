package omniseller.omniseller_be.shop.importer;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class CsvTableReader {

    private static final String TOO_MANY_ROWS = "Tệp có hơn %d dòng, hãy tách thành nhiều tệp nhỏ hơn";
    private static final String UNCLOSED_QUOTE = "Tệp CSV có dấu ngoặc kép chưa đóng";
    private static final char QUOTE = '"';
    private static final char[] DELIMITERS = {',', ';', '\t'};
    private static final String LEGACY_VIETNAMESE_CHARSET = "windows-1258";

    private final int maxRows;

    public CsvTableReader(int maxRows) {
        this.maxRows = maxRows;
    }

    public ImportTable read(byte[] data) {
        String text = decode(data);
        char delimiter = detectDelimiter(text);
        return new ImportTable(parse(text, delimiter));
    }

    static String decode(byte[] data) {
        if (startsWith(data, 0xEF, 0xBB, 0xBF)) {
            return new String(data, 3, data.length - 3, StandardCharsets.UTF_8);
        }
        if (startsWith(data, 0xFF, 0xFE)) {
            return new String(data, 2, data.length - 2, StandardCharsets.UTF_16LE);
        }
        if (startsWith(data, 0xFE, 0xFF)) {
            return new String(data, 2, data.length - 2, StandardCharsets.UTF_16BE);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(data))
                .toString();
        } catch (CharacterCodingException ex) {
            Charset fallback = Charset.isSupported(LEGACY_VIETNAMESE_CHARSET)
                ? Charset.forName(LEGACY_VIETNAMESE_CHARSET)
                : StandardCharsets.ISO_8859_1;
            return new String(data, fallback);
        }
    }

    static char detectDelimiter(String text) {
        int[] counts = new int[DELIMITERS.length];
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == QUOTE) {
                quoted = !quoted;
            } else if (!quoted && (c == '\n' || c == '\r')) {
                if (sum(counts) > 0) {
                    break;
                }
            } else if (!quoted) {
                for (int d = 0; d < DELIMITERS.length; d++) {
                    if (c == DELIMITERS[d]) {
                        counts[d]++;
                    }
                }
            }
        }
        int best = 0;
        for (int d = 1; d < DELIMITERS.length; d++) {
            if (counts[d] > counts[best]) {
                best = d;
            }
        }
        return DELIMITERS[best];
    }

    private List<ImportRow> parse(String text, char delimiter) {
        List<ImportRow> rows = new ArrayList<>();
        List<ImportCell> cells = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean fieldStarted = false;
        int record = 0;
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == QUOTE) {
                    if (i + 1 < length && text.charAt(i + 1) == QUOTE) {
                        field.append(QUOTE);
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(c);
                }
                continue;
            }
            if (c == QUOTE && field.toString().isBlank()) {
                field.setLength(0);
                quoted = true;
                fieldStarted = true;
            } else if (c == delimiter) {
                cells.add(ImportCell.text(field.toString().strip()));
                field.setLength(0);
                fieldStarted = true;
            } else if (c == '\r' || c == '\n') {
                if (c == '\r' && i + 1 < length && text.charAt(i + 1) == '\n') {
                    i++;
                }
                record++;
                addRow(rows, record, cells, field, fieldStarted);
                cells = new ArrayList<>();
                field.setLength(0);
                fieldStarted = false;
            } else {
                field.append(c);
                fieldStarted = true;
            }
        }
        if (quoted) {
            throw new ImportFileException(UNCLOSED_QUOTE);
        }
        addRow(rows, record + 1, cells, field, fieldStarted || !cells.isEmpty());
        return rows;
    }

    private void addRow(List<ImportRow> rows, int record, List<ImportCell> cells, StringBuilder field,
                        boolean hasContent) {
        if (!hasContent && cells.isEmpty()) {
            return;
        }
        cells.add(ImportCell.text(field.toString().strip()));
        if (rows.size() >= maxRows) {
            throw new ImportFileException(TOO_MANY_ROWS.formatted(maxRows));
        }
        rows.add(new ImportRow(record, List.copyOf(cells)));
    }

    private static boolean startsWith(byte[] data, int... prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((data[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static int sum(int[] values) {
        int total = 0;
        for (int value : values) {
            total += value;
        }
        return total;
    }
}
