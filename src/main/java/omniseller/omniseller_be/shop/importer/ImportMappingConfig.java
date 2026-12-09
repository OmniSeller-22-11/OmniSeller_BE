package omniseller.omniseller_be.shop.importer;

import java.util.List;
import java.util.Map;

public record ImportMappingConfig(
    int headerScanRows,
    int descriptionScanRows,
    List<String> datePatterns,
    Map<String, ReportMapping> reports
) {

    public record ReportMapping(
        Map<String, FieldSpec> fields,
        Map<String, List<String>> statuses
    ) {
    }

    public record FieldSpec(
        boolean required,
        List<String> aliases
    ) {

        public String label() {
            return aliases.isEmpty() ? "" : aliases.getFirst();
        }
    }
}
