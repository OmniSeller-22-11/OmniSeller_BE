package omniseller.omniseller_be.shop;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.shop.config.SyncProperties;
import omniseller.omniseller_be.shop.importer.ImportMappingProvider;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.List;

public final class SyncTestFixtures {

    private SyncTestFixtures() {
    }

    public static SyncProperties properties() {
        return properties(2, 100_000, 209_715_200L);
    }

    public static SyncProperties properties(int chunkSize, int maxRows, long maxUncompressedBytes) {
        return new SyncProperties(
            new SyncProperties.Worker(true, 5_000, 60_000, 5, 15, 20),
            new SyncProperties.Retry(List.of(1, 5, 15)),
            new SyncProperties.FileImport(20_971_520L, maxUncompressedBytes, maxRows, chunkSize, 200,
                "Asia/Ho_Chi_Minh", "classpath:sync/import-columns.json", List.of("csv", "xlsx")),
            new SyncProperties.Alert(true, 24, "http://localhost:3000")
        );
    }

    public static ImportMappingProvider mappingProvider() {
        return new ImportMappingProvider(new DefaultResourceLoader(), new ObjectMapper(), properties());
    }
}
