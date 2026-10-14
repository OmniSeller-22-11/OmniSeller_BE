package omniseller.omniseller_be.auth.dto.response;

public record AuthResponse(
    String accessToken,
    String refreshToken,
    UserInfo user,
    WorkspaceInfo workspace
) {}
