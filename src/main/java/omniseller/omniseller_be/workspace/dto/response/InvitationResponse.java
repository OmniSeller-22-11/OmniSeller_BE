package omniseller.omniseller_be.workspace.dto.response;

import java.time.Instant;

public record InvitationResponse(
    String workspaceName,
    String email,
    String role,
    String invitedBy,
    Instant expiresAt,
    boolean expired,
    boolean needsPassword
) {
}
