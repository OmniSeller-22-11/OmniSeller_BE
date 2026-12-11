package omniseller.omniseller_be.common.event;

import java.util.UUID;

public record WorkspaceDataChangedEvent(UUID workspaceId, UUID shopId) {
}
