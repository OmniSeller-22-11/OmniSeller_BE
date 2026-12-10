package omniseller.omniseller_be.workspace.config;

import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.PermissionModule;

import java.util.Map;

public record RoleTemplates(Map<MemberRole, Map<PermissionModule, Grant>> roles) {

    public record Grant(boolean view, boolean edit) {
    }

    public Map<PermissionModule, Grant> forRole(MemberRole role) {
        return roles.getOrDefault(role, Map.of());
    }
}
