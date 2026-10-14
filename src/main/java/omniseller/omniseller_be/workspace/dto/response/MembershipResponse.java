package omniseller.omniseller_be.workspace.dto.response;

import java.util.List;
import java.util.UUID;

public record MembershipResponse(
    UUID id,
    String userName,
    String email,
    String avatarInitials,
    String role,
    String status,
    String lastActiveAt,
    List<ShopAccessInfo> shopAccess,
    PermissionSet permissions
) {
    public record ShopAccessInfo(UUID shopId, String shopName, String channel) {}

    public record PermissionSet(
        PermEntry products,
        PermEntry stores,
        PermEntry aiTasks,
        PermEntry settings
    ) {
        public record PermEntry(boolean view, boolean edit) {}
    }
}
