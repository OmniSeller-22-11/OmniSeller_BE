package omniseller.omniseller_be.common.event;

import java.util.UUID;

public record SyncJobFailedEvent(
    UUID workspaceId,
    UUID shopId,
    long jobId,
    String source,
    String jobType,
    String message
) {
}
