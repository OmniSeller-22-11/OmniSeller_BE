package omniseller.omniseller_be.shop.connector;

import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;

import java.util.UUID;

public record SyncJobDescriptor(
    long jobId,
    UUID workspaceId,
    UUID shopId,
    Channel channel,
    SyncJobType jobType,
    SyncSource source,
    int attempts
) {
}
