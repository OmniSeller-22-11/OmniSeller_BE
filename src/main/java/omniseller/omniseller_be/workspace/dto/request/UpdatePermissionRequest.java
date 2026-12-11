package omniseller.omniseller_be.workspace.dto.request;

import jakarta.validation.constraints.NotNull;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.PermissionModule;

import java.util.List;
import java.util.UUID;

public record UpdatePermissionRequest(
    List<PermissionEntry> permissions,
    MemberRole role,
    Boolean allShops,
    List<UUID> shopIds
) {
    public record PermissionEntry(@NotNull PermissionModule module, boolean canView, boolean canEdit) {}
}
