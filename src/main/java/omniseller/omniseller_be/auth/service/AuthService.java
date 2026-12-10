package omniseller.omniseller_be.auth.service;

import omniseller.omniseller_be.auth.dto.request.LoginRequest;
import omniseller.omniseller_be.auth.dto.request.RegisterRequest;
import omniseller.omniseller_be.auth.dto.response.AuthWithRefresh;
import omniseller.omniseller_be.auth.dto.response.GoogleAuthResult;

import omniseller.omniseller_be.auth.dto.response.WorkspaceInfo;
import omniseller.omniseller_be.workspace.dto.request.AcceptInvitationRequest;
import omniseller.omniseller_be.workspace.dto.response.InvitationResponse;

import java.util.List;
import java.util.UUID;

public interface AuthService {

    AuthWithRefresh register(RegisterRequest request);

    AuthWithRefresh login(LoginRequest request);

    GoogleAuthResult loginWithGoogle(String idToken);

    AuthWithRefresh refresh(String rawRefreshToken);

    void logout(UUID userId, UUID workspaceId);

    InvitationResponse getInvitation(String token);

    AuthWithRefresh acceptInvitation(AcceptInvitationRequest request, UUID currentUserId);

    List<WorkspaceInfo> workspaces(UUID userId);

    AuthWithRefresh switchWorkspace(UUID userId, UUID workspaceId);
}
