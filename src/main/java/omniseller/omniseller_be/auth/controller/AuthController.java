package omniseller.omniseller_be.auth.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.auth.dto.request.LoginRequest;
import omniseller.omniseller_be.auth.dto.request.RefreshRequest;
import omniseller.omniseller_be.auth.dto.request.RegisterRequest;
import omniseller.omniseller_be.auth.dto.response.AuthResponse;
import omniseller.omniseller_be.auth.service.AuthService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.JwtClaims;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.login(request)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.refresh(request)));
    }

    @DeleteMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@CurrentUser JwtClaims claims) {
        authService.logout(claims.userId(), claims.workspaceId());
        return ResponseEntity.ok(ApiResponse.ok(null));
    }
}
