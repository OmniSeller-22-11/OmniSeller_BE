package omniseller.omniseller_be.workspace.dto.response;

import java.util.UUID;

public record WorkspaceResponse(UUID id, String name, int memberCount, int shopCount) {}
