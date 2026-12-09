package omniseller.omniseller_be.auth.dto.response;

import java.util.UUID;

public record UserInfo(UUID id, String email, String name, String avatarInitials, boolean platformAdmin) {}
