package omniseller.omniseller_be.shop.importer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ImportHeaderResolver {

    private ImportHeaderResolver() {
    }

    public static ResolvedHeader resolve(ImportTable table, ImportMappingConfig.ReportMapping mapping, int scanRows) {
        int bestPosition = -1;
        Map<String, Integer> bestColumns = Map.of();
        int limit = Math.min(scanRows, table.rows().size());
        for (int position = 0; position < limit; position++) {
            Map<String, Integer> columns = match(table.rows().get(position), mapping);
            if (columns.size() > bestColumns.size()) {
                bestColumns = columns;
                bestPosition = position;
            }
        }
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, ImportMappingConfig.FieldSpec> field : mapping.fields().entrySet()) {
            if (field.getValue().required() && !bestColumns.containsKey(field.getKey())) {
                missing.add(field.getValue().label());
            }
        }
        return new ResolvedHeader(bestPosition, bestColumns, List.copyOf(missing));
    }

    private static Map<String, Integer> match(ImportRow row, ImportMappingConfig.ReportMapping mapping) {
        Map<String, Integer> positions = new HashMap<>();
        for (int index = 0; index < row.cells().size(); index++) {
            String key = ImportText.key(row.cells().get(index).value());
            if (!key.isEmpty()) {
                positions.putIfAbsent(key, index);
            }
        }
        Map<String, Integer> columns = new LinkedHashMap<>();
        for (Map.Entry<String, ImportMappingConfig.FieldSpec> field : mapping.fields().entrySet()) {
            for (String alias : field.getValue().aliases()) {
                Integer column = positions.get(ImportText.key(alias));
                if (column != null) {
                    columns.put(field.getKey(), column);
                    break;
                }
            }
        }
        return columns;
    }
}
