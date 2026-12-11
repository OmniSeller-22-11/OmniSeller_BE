package omniseller.omniseller_be.shop.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.sync")
public record SyncProperties(
    Worker worker,
    Retry retry,
    FileImport fileImport,
    Alert alert
) {

    public record Alert(
        boolean enabled,
        int cooldownHours,
        String frontendUrl
    ) {
    }

    public record Worker(
        boolean enabled,
        long pollIntervalMs,
        long staleCheckIntervalMs,
        int batchSize,
        int staleAfterMinutes,
        int historySize
    ) {
    }

    public record Retry(
        List<Integer> backoffMinutes
    ) {
    }

    public record FileImport(
        long maxBytes,
        long maxUncompressedBytes,
        int maxRows,
        int chunkSize,
        int maxErrors,
        String zone,
        String mappingLocation,
        List<String> allowedExtensions
    ) {
    }
}
