package omniseller.omniseller_be.workspace.service;

import java.time.Instant;

public interface InvitationMailer {

    boolean send(String email, String inviterName, String workspaceName, String role, String link, Instant expiresAt,
                 String idempotencyKey);
}
