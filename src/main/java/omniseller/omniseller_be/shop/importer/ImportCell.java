package omniseller.omniseller_be.shop.importer;

public record ImportCell(String value, boolean numeric) {

    private static final ImportCell EMPTY = new ImportCell("", false);

    public static ImportCell text(String value) {
        return value == null || value.isEmpty() ? EMPTY : new ImportCell(value, false);
    }

    public static ImportCell number(String value) {
        return value == null || value.isEmpty() ? EMPTY : new ImportCell(value, true);
    }

    public static ImportCell empty() {
        return EMPTY;
    }

    public boolean isBlank() {
        return value.isBlank();
    }
}
