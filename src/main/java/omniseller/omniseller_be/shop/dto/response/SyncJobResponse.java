package omniseller.omniseller_be.shop.dto.response;

import java.time.Instant;
import java.util.List;

public record SyncJobResponse(
    Long id,
    String jobType,
    String source,
    String status,
    int totalItems,
    int processedItems,
    int failedItems,
    int attempts,
    String errorMessage,
    List<SyncRowErrorResponse> errors,
    Instant queuedAt,
    Instant startedAt,
    Instant finishedAt,
    Instant nextRunAt
) {
}
