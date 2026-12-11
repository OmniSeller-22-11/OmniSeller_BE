package omniseller.omniseller_be.shop.importer;

import java.util.List;
import java.util.Map;

public record ResolvedHeader(
    int headerPosition,
    Map<String, Integer> columns,
    List<String> missingLabels
) {

    public boolean isComplete() {
        return missingLabels.isEmpty();
    }

    public Integer column(String field) {
        return columns.get(field);
    }

    public boolean has(String field) {
        return columns.containsKey(field);
    }
}
