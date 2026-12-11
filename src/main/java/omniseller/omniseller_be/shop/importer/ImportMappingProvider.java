package omniseller.omniseller_be.shop.importer;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.order.enums.OrderStatus;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ImportMappingProvider {

    private final ImportMappingConfig config;

    public ImportMappingProvider(ResourceLoader resourceLoader, ObjectMapper objectMapper, SyncProperties properties) {
        this.config = load(resourceLoader.getResource(properties.fileImport().mappingLocation()), objectMapper);
    }

    public ImportMappingConfig config() {
        return config;
    }

    public ImportMappingConfig.ReportMapping report(ImportReportType type) {
        return config.reports().get(type.toJson());
    }

    static ImportMappingConfig load(Resource resource, ObjectMapper objectMapper) {
        try (InputStream input = resource.getInputStream()) {
            ImportMappingConfig config = objectMapper.readValue(input, ImportMappingConfig.class);
            validate(config);
            return config;
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot load import column mapping from " + resource.getDescription(), ex);
        }
    }

    private static void validate(ImportMappingConfig config) {
        for (ImportReportType type : ImportReportType.values()) {
            ImportMappingConfig.ReportMapping report = config.reports().get(type.toJson());
            if (report == null || report.fields() == null || report.fields().isEmpty()) {
                throw new IllegalStateException("Import mapping has no fields for report " + type.toJson());
            }
            report.fields().forEach((name, spec) -> {
                if (spec.aliases() == null || spec.aliases().isEmpty()) {
                    throw new IllegalStateException("Import field " + name + " has no aliases");
                }
            });
        }
        Set<String> orderStatuses = Arrays.stream(OrderStatus.values())
            .map(OrderStatus::toJson)
            .collect(Collectors.toSet());
        ImportMappingConfig.ReportMapping orders = config.reports().get(ImportReportType.ORDERS.toJson());
        if (orders.statuses() == null || !orderStatuses.containsAll(orders.statuses().keySet())) {
            throw new IllegalStateException("Import order statuses must be one of " + orderStatuses);
        }
    }
}
