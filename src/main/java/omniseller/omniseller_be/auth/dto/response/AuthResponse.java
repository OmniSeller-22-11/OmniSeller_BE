package omniseller.omniseller_be.auth.dto.response;

public record AuthResponse(
    String accessToken,
    UserInfo user,
    WorkspaceInfo workspace
) {}
