package omniseller.omniseller_be.common.security;

import java.util.UUID;

public interface JwtUtil {

    String generateAccessToken(UUID userId, UUID workspaceId, String role);

    String generateRefreshToken();

    JwtClaims parseAccessToken(String token);
}
