package omniseller.omniseller_be.workspace.dto.response;

import java.time.Instant;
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
    boolean allShops,
    List<ShopAccessInfo> shopAccess,
    PermissionSet permissions,
    Instant inviteExpiresAt,
    String inviteUrl,
    Boolean inviteEmailSent
) {
    public MembershipResponse withInviteEmailSent(boolean sent) {
        return new MembershipResponse(id, userName, email, avatarInitials, role, status, lastActiveAt, allShops,
            shopAccess, permissions, inviteExpiresAt, inviteUrl, sent);
    }

    public record ShopAccessInfo(UUID shopId, String shopName, String channel) {}

    public record PermissionSet(
        PermEntry products,
        PermEntry pricing,
        PermEntry ads,
        PermEntry promotions,
        PermEntry reports,
        PermEntry stores,
        PermEntry aiTasks,
        PermEntry settings
    ) {
        public record PermEntry(boolean view, boolean edit) {}
    }
}
