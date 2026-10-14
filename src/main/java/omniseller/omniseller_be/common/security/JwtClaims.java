package omniseller.omniseller_be.common.security;

import java.util.UUID;

public record JwtClaims(UUID userId, UUID workspaceId, String role) {
}
