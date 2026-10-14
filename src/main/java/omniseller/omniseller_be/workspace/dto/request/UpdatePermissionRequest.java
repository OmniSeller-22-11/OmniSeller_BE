package omniseller.omniseller_be.workspace.dto.request;

import omniseller.omniseller_be.workspace.enums.PermissionModule;

import java.util.List;

public record UpdatePermissionRequest(List<PermissionEntry> permissions) {
    public record PermissionEntry(PermissionModule module, boolean canView, boolean canEdit) {}
}
