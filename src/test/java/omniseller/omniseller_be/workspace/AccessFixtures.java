package omniseller.omniseller_be.workspace;

import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.PermissionModule;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class AccessFixtures {

    private AccessFixtures() {
    }

    public static WorkspaceAccess owner(UUID workspaceId, UUID membershipId) {
        WorkspaceAccess access = new WorkspaceAccess(workspaceId, membershipId, MemberRole.OWNER, Map.of(), true,
            Set.of(), "127.0.0.1");
        WorkspaceAccessHolder.set(access);
        return access;
    }

    public static WorkspaceAccess staff(UUID workspaceId, UUID membershipId, Set<UUID> shops,
                                        Map<PermissionModule, WorkspaceAccess.Grant> grants) {
        Map<PermissionModule, WorkspaceAccess.Grant> all = new EnumMap<>(PermissionModule.class);
        all.putAll(grants);
        WorkspaceAccess access = new WorkspaceAccess(workspaceId, membershipId, MemberRole.STAFF, all, shops.isEmpty(),
            shops, "127.0.0.1");
        WorkspaceAccessHolder.set(access);
        return access;
    }
}
