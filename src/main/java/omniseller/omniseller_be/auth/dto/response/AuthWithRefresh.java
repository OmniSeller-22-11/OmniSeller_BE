package omniseller.omniseller_be.auth.dto.response;

public record AuthWithRefresh(AuthResponse response, String rawRefreshToken) {}
