package omniseller.omniseller_be.common.security;

import java.util.UUID;

public record AuthResult(UUID userId, String email, String name, boolean isNewUser) {
}
