package omniseller.omniseller_be.auth.controller;

import java.util.UUID;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import omniseller.omniseller_be.auth.dto.response.WorkspaceInfo;
import omniseller.omniseller_be.workspace.dto.response.InvitationResponse;
import omniseller.omniseller_be.workspace.dto.request.AcceptInvitationRequest;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import omniseller.omniseller_be.auth.dto.request.GoogleLoginRequest;
import omniseller.omniseller_be.auth.dto.request.LoginRequest;
import omniseller.omniseller_be.auth.dto.request.RegisterRequest;
import omniseller.omniseller_be.auth.dto.response.AuthResponse;
import omniseller.omniseller_be.auth.dto.response.AuthWithRefresh;
import omniseller.omniseller_be.auth.dto.response.GoogleAuthResult;
import omniseller.omniseller_be.auth.service.AuthService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.common.security.FeatureExempt;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@FeatureExempt("Sign-in, invitations and workspace switching run before a workspace plan applies")
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REFRESH_COOKIE = "omni_refresh";
    private static final int REFRESH_MAX_AGE = 2592000;

    private final AuthService authService;
    private final boolean refreshCookieSecure;

    public AuthController(AuthService authService,
                          @Value("${app.auth.cookie.secure:false}") boolean refreshCookieSecure) {
        this.authService = authService;
        this.refreshCookieSecure = refreshCookieSecure;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletResponse servletResponse) {
        AuthWithRefresh result = authService.register(request);
        addRefreshCookie(servletResponse, result.rawRefreshToken());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(result.response()));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse servletResponse) {
        AuthWithRefresh result = authService.login(request);
        addRefreshCookie(servletResponse, result.rawRefreshToken());
        return ResponseEntity.ok(ApiResponse.ok(result.response()));
    }

    @PostMapping("/google")
    public ResponseEntity<ApiResponse<AuthResponse>> loginWithGoogle(
            @Valid @RequestBody GoogleLoginRequest request,
            HttpServletResponse servletResponse) {
        GoogleAuthResult result = authService.loginWithGoogle(request.credential());
        addRefreshCookie(servletResponse, result.auth().rawRefreshToken());
        if (result.newUser()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(result.auth().response()));
        }
        return ResponseEntity.ok(ApiResponse.ok(result.auth().response()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        String refreshToken = extractRefreshCookie(servletRequest);
        if (refreshToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(401, "Unauthorized", "Missing refresh token", "/api/auth/refresh"));
        }
        AuthWithRefresh result = authService.refresh(refreshToken);
        addRefreshCookie(servletResponse, result.rawRefreshToken());
        return ResponseEntity.ok(ApiResponse.ok(result.response()));
    }

    @DeleteMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CurrentUser JwtClaims claims,
            HttpServletResponse servletResponse) {
        authService.logout(claims.userId(), claims.workspaceId());
        clearRefreshCookie(servletResponse);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @GetMapping("/invitations/{token}")
    public ResponseEntity<ApiResponse<InvitationResponse>> getInvitation(@PathVariable String token) {
        return ResponseEntity.ok(ApiResponse.ok(authService.getInvitation(token)));
    }

    @PostMapping("/invitations/accept")
    public ResponseEntity<ApiResponse<AuthResponse>> acceptInvitation(
            @CurrentUser JwtClaims claims,
            @Valid @RequestBody AcceptInvitationRequest request,
            HttpServletResponse servletResponse) {
        AuthWithRefresh result = authService.acceptInvitation(request, claims == null ? null : claims.userId());
        addRefreshCookie(servletResponse, result.rawRefreshToken());
        return ResponseEntity.ok(ApiResponse.ok(result.response()));
    }

    @GetMapping("/workspaces")
    public ResponseEntity<ApiResponse<List<WorkspaceInfo>>> workspaces(@CurrentUser JwtClaims claims) {
        return ResponseEntity.ok(ApiResponse.ok(authService.workspaces(claims.userId())));
    }

    @PostMapping("/switch-workspace/{workspaceId}")
    public ResponseEntity<ApiResponse<AuthResponse>> switchWorkspace(
            @CurrentUser JwtClaims claims,
            @PathVariable UUID workspaceId,
            HttpServletResponse servletResponse) {
        AuthWithRefresh result = authService.switchWorkspace(claims.userId(), workspaceId);
        addRefreshCookie(servletResponse, result.rawRefreshToken());
        return ResponseEntity.ok(ApiResponse.ok(result.response()));
    }

    private void addRefreshCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, token)
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Strict")
            .path("/api/auth")
            .maxAge(REFRESH_MAX_AGE)
            .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, "")
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Strict")
            .path("/api/auth")
            .maxAge(0)
            .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String extractRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if (REFRESH_COOKIE.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
