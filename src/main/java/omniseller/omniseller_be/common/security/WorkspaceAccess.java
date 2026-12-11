package omniseller.omniseller_be.common.security;

import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.PermissionModule;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record WorkspaceAccess(
    UUID workspaceId,
    UUID membershipId,
    MemberRole role,
    Map<PermissionModule, Grant> grants,
    boolean allShops,
    Set<UUID> shopIds,
    String ipAddress
) {

    public record Grant(boolean view, boolean edit) {
    }

    public boolean owner() {
        return role == MemberRole.OWNER;
    }

    public boolean can(PermissionModule module, boolean edit) {
        if (owner()) {
            return true;
        }
        Grant grant = grants.get(module);
        return grant != null && (edit ? grant.edit() : grant.view());
    }

    public boolean canSeeShop(UUID shopId) {
        return owner() || allShops || shopId != null && shopIds.contains(shopId);
    }
}
