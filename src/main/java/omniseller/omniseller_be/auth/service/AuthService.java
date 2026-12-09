package omniseller.omniseller_be.auth.service;

import omniseller.omniseller_be.auth.dto.request.LoginRequest;
import omniseller.omniseller_be.auth.dto.request.RegisterRequest;
import omniseller.omniseller_be.auth.dto.response.AuthWithRefresh;
import omniseller.omniseller_be.auth.dto.response.GoogleAuthResult;

import java.util.UUID;

public interface AuthService {

    AuthWithRefresh register(RegisterRequest request);

    AuthWithRefresh login(LoginRequest request);

    GoogleAuthResult loginWithGoogle(String idToken);

    AuthWithRefresh refresh(String rawRefreshToken);

    void logout(UUID userId, UUID workspaceId);
}
