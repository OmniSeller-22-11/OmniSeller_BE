package omniseller.omniseller_be.shop.importer;

import java.util.List;

public record ImportRow(int number, List<ImportCell> cells) {

    public ImportCell cell(Integer column) {
        if (column == null || column < 0 || column >= cells.size()) {
            return ImportCell.empty();
        }
        return cells.get(column);
    }

    public boolean isBlank() {
        return cells.stream().allMatch(ImportCell::isBlank);
    }
}
