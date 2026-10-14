package omniseller.omniseller_be.auth.service;

import omniseller.omniseller_be.auth.dto.request.LoginRequest;
import omniseller.omniseller_be.auth.dto.request.RefreshRequest;
import omniseller.omniseller_be.auth.dto.request.RegisterRequest;
import omniseller.omniseller_be.auth.dto.response.AuthResponse;

import java.util.UUID;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(RefreshRequest request);

    void logout(UUID userId, UUID workspaceId);
}
