package omniseller.omniseller_be.shop.importer;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class XlsxTableReader {

    private static final String WORKBOOK = "xl/workbook.xml";
    private static final String WORKBOOK_RELS = "xl/_rels/workbook.xml.rels";
    private static final String SHARED_STRINGS = "xl/sharedStrings.xml";
    private static final String WORKSHEET_PREFIX = "xl/worksheets/";
    private static final String DEFAULT_SHEET = "xl/worksheets/sheet1.xml";
    private static final String XL_FOLDER = "xl/";
    private static final String RELATIONSHIP_NAMESPACE =
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String UNREADABLE = "Không đọc được tệp Excel, hãy lưu lại dưới dạng .xlsx hoặc .csv";
    private static final String TOO_LARGE = "Tệp Excel giải nén quá lớn, hãy tách thành nhiều tệp nhỏ hơn";
    private static final String TOO_MANY_ROWS = "Tệp có hơn %d dòng, hãy tách thành nhiều tệp nhỏ hơn";
    private static final String NO_SHEET = "Tệp Excel không có trang tính nào";
    private static final int MAX_ENTRIES = 10_000;
    private static final int MAX_COLUMNS = 1_024;
    private static final int BUFFER_SIZE = 8_192;

    private final int maxRows;
    private final long maxUncompressedBytes;
    private final XMLInputFactory xmlInputFactory;

    public XlsxTableReader(int maxRows, long maxUncompressedBytes) {
        this.maxRows = maxRows;
        this.maxUncompressedBytes = maxUncompressedBytes;
        this.xmlInputFactory = XMLInputFactory.newFactory();
        this.xmlInputFactory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        this.xmlInputFactory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        this.xmlInputFactory.setProperty(XMLInputFactory.IS_COALESCING, true);
    }

    public ImportTable read(byte[] data) {
        Map<String, byte[]> entries = unzip(data);
        String sheetPath = firstSheetPath(entries);
        byte[] sheet = entries.get(sheetPath);
        if (sheet == null) {
            throw new ImportFileException(NO_SHEET);
        }
        List<String> sharedStrings = entries.containsKey(SHARED_STRINGS)
            ? readSharedStrings(entries.get(SHARED_STRINGS))
            : List.of();
        return new ImportTable(readSheet(sheet, sharedStrings));
    }

    private Map<String, byte[]> unzip(byte[] data) {
        Map<String, byte[]> entries = new HashMap<>();
        long total = 0;
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            byte[] buffer = new byte[BUFFER_SIZE];
            while ((entry = zip.getNextEntry()) != null) {
                if (++count > MAX_ENTRIES) {
                    throw new ImportFileException(TOO_LARGE);
                }
                String name = entry.getName();
                boolean needed = name.equals(WORKBOOK) || name.equals(WORKBOOK_RELS)
                    || name.equals(SHARED_STRINGS) || name.startsWith(WORKSHEET_PREFIX);
                ByteArrayOutputStream out = needed ? new ByteArrayOutputStream() : null;
                int read;
                while ((read = zip.read(buffer)) > 0) {
                    total += read;
                    if (total > maxUncompressedBytes) {
                        throw new ImportFileException(TOO_LARGE);
                    }
                    if (out != null) {
                        out.write(buffer, 0, read);
                    }
                }
                if (out != null) {
                    entries.put(name, out.toByteArray());
                }
            }
        } catch (IOException ex) {
            throw new ImportFileException(UNREADABLE, ex);
        }
        if (entries.isEmpty()) {
            throw new ImportFileException(UNREADABLE);
        }
        return entries;
    }

    private String firstSheetPath(Map<String, byte[]> entries) {
        byte[] workbook = entries.get(WORKBOOK);
        byte[] rels = entries.get(WORKBOOK_RELS);
        if (workbook == null || rels == null) {
            return DEFAULT_SHEET;
        }
        String relationshipId = firstSheetRelationshipId(workbook);
        if (relationshipId == null) {
            return DEFAULT_SHEET;
        }
        String target = relationshipTarget(rels, relationshipId);
        if (target == null) {
            return DEFAULT_SHEET;
        }
        return target.startsWith("/") ? target.substring(1) : XL_FOLDER + target;
    }

    private String firstSheetRelationshipId(byte[] workbook) {
        return withReader(workbook, reader -> {
            while (reader.hasNext()) {
                if (reader.next() == XMLStreamConstants.START_ELEMENT && "sheet".equals(reader.getLocalName())) {
                    return reader.getAttributeValue(RELATIONSHIP_NAMESPACE, "id");
                }
            }
            return null;
        });
    }

    private String relationshipTarget(byte[] rels, String relationshipId) {
        return withReader(rels, reader -> {
            while (reader.hasNext()) {
                if (reader.next() == XMLStreamConstants.START_ELEMENT
                    && "Relationship".equals(reader.getLocalName())
                    && relationshipId.equals(reader.getAttributeValue(null, "Id"))) {
                    return reader.getAttributeValue(null, "Target");
                }
            }
            return null;
        });
    }

    private List<String> readSharedStrings(byte[] xml) {
        return withReader(xml, reader -> {
            List<String> strings = new ArrayList<>();
            StringBuilder current = null;
            int phoneticDepth = 0;
            boolean inText = false;
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String name = reader.getLocalName();
                    if ("si".equals(name)) {
                        current = new StringBuilder();
                    } else if ("rPh".equals(name)) {
                        phoneticDepth++;
                    } else if ("t".equals(name)) {
                        inText = phoneticDepth == 0;
                    }
                } else if (event == XMLStreamConstants.CHARACTERS && inText && current != null) {
                    current.append(reader.getText());
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    String name = reader.getLocalName();
                    if ("t".equals(name)) {
                        inText = false;
                    } else if ("rPh".equals(name)) {
                        phoneticDepth--;
                    } else if ("si".equals(name) && current != null) {
                        strings.add(current.toString());
                        current = null;
                    }
                }
            }
            return strings;
        });
    }

    private List<ImportRow> readSheet(byte[] xml, List<String> sharedStrings) {
        return withReader(xml, reader -> {
            List<ImportRow> rows = new ArrayList<>();
            List<ImportCell> cells = null;
            int rowNumber = 0;
            int nextColumn = 0;
            int column = 0;
            String type = null;
            StringBuilder value = null;
            boolean inValue = false;
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String name = reader.getLocalName();
                    if ("row".equals(name)) {
                        String reference = reader.getAttributeValue(null, "r");
                        rowNumber = reference != null ? Integer.parseInt(reference) : rowNumber + 1;
                        cells = new ArrayList<>();
                        nextColumn = 0;
                    } else if ("c".equals(name) && cells != null) {
                        String reference = reader.getAttributeValue(null, "r");
                        column = reference != null ? columnIndex(reference) : nextColumn;
                        type = reader.getAttributeValue(null, "t");
                        value = new StringBuilder();
                    } else if (("v".equals(name) || "t".equals(name)) && value != null) {
                        inValue = true;
                    }
                } else if (event == XMLStreamConstants.CHARACTERS && inValue) {
                    value.append(reader.getText());
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    String name = reader.getLocalName();
                    if ("v".equals(name) || "t".equals(name)) {
                        inValue = false;
                    } else if ("c".equals(name) && cells != null && value != null) {
                        if (column < MAX_COLUMNS) {
                            while (cells.size() < column) {
                                cells.add(ImportCell.empty());
                            }
                            cells.add(toCell(type, value.toString(), sharedStrings));
                        }
                        nextColumn = column + 1;
                        value = null;
                    } else if ("row".equals(name) && cells != null) {
                        if (rows.size() >= maxRows) {
                            throw new ImportFileException(TOO_MANY_ROWS.formatted(maxRows));
                        }
                        rows.add(new ImportRow(rowNumber, List.copyOf(cells)));
                        cells = null;
                    }
                }
            }
            return rows;
        });
    }

    private ImportCell toCell(String type, String raw, List<String> sharedStrings) {
        if (type == null || "n".equals(type)) {
            return ImportCell.number(raw.strip());
        }
        return switch (type) {
            case "s" -> {
                int index = Integer.parseInt(raw.strip());
                yield ImportCell.text(index >= 0 && index < sharedStrings.size() ? sharedStrings.get(index).strip() : "");
            }
            case "b" -> ImportCell.text("1".equals(raw.strip()) ? "TRUE" : "FALSE");
            case "e" -> ImportCell.empty();
            default -> ImportCell.text(raw.strip());
        };
    }

    static int columnIndex(String reference) {
        int index = 0;
        for (int i = 0; i < reference.length(); i++) {
            char c = reference.charAt(i);
            if (c < 'A' || c > 'Z') {
                break;
            }
            index = index * 26 + (c - 'A' + 1);
        }
        return index - 1;
    }

    private <T> T withReader(byte[] xml, XmlReading<T> reading) {
        XMLStreamReader reader = null;
        try (InputStream input = new ByteArrayInputStream(xml)) {
            reader = xmlInputFactory.createXMLStreamReader(input);
            return reading.read(reader);
        } catch (XMLStreamException | IOException | NumberFormatException ex) {
            throw new ImportFileException(UNREADABLE, ex);
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (XMLStreamException ignored) {
                }
            }
        }
    }

    @FunctionalInterface
    private interface XmlReading<T> {
        T read(XMLStreamReader reader) throws XMLStreamException;
    }
}
