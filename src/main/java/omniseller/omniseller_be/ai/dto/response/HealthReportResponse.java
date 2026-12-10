package omniseller.omniseller_be.ai.dto.response;

import java.time.Instant;
import java.util.List;

public record HealthReportResponse(
    Instant generatedAt,
    boolean ready,
    int shopCount,
    int syncedShopCount,
    Instant firstSyncAt,
    int windowDays,
    int productCount,
    int soldProductCount,
    List<HealthSection> sections
) {
}
