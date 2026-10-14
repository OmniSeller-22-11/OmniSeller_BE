package omniseller.omniseller_be.shop.dto.response;

import java.time.Instant;

public record SyncJobResponse(
    Long id,
    String jobType,
    String status,
    int totalItems,
    int processedItems,
    Instant startedAt,
    Instant finishedAt
) {}
