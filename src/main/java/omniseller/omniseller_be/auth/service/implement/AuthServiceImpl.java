package omniseller.omniseller_be.auth.service.implement;

import java.util.List;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.workspace.dto.response.InvitationResponse;
import omniseller.omniseller_be.workspace.dto.request.AcceptInvitationRequest;
import omniseller.omniseller_be.workspace.dto.AcceptedInvitation;
import omniseller.omniseller_be.workspace.service.WorkspaceService;
import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.auth.dto.request.LoginRequest;
import omniseller.omniseller_be.auth.dto.request.RegisterRequest;
import omniseller.omniseller_be.auth.dto.response.AuthResponse;
import omniseller.omniseller_be.auth.dto.response.AuthWithRefresh;
import omniseller.omniseller_be.auth.dto.response.GoogleAuthResult;
import omniseller.omniseller_be.auth.dto.response.UserInfo;
import omniseller.omniseller_be.auth.dto.response.WorkspaceInfo;
import omniseller.omniseller_be.auth.entity.RefreshToken;
import omniseller.omniseller_be.auth.entity.UserAccount;
import omniseller.omniseller_be.auth.google.GoogleIdentity;
import omniseller.omniseller_be.auth.google.GoogleTokenVerifier;
import omniseller.omniseller_be.auth.repository.RefreshTokenRepository;
import omniseller.omniseller_be.auth.repository.UserAccountRepository;
import omniseller.omniseller_be.auth.service.AuthService;
import omniseller.omniseller_be.billing.entity.Plan;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.billing.repository.PlanRepository;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ConflictException;
import omniseller.omniseller_be.common.exception.UnauthorizedException;
import omniseller.omniseller_be.common.security.AuthResult;
import omniseller.omniseller_be.common.security.CredentialsAuthProvider;
import omniseller.omniseller_be.common.security.JwtUtil;
import omniseller.omniseller_be.common.service.PlatformAdminService;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.entity.Permission;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.MemberStatus;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import omniseller.omniseller_be.workspace.repository.PermissionRepository;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private static final String DEFAULT_PLAN_CODE = "standard";
    private static final String GOOGLE_WORKSPACE_PREFIX = "Cửa hàng của ";
    private static final String GOOGLE_LOGIN_DESCRIPTION = " đăng nhập bằng Google";
    private static final int MAX_NAME_LENGTH = 100;
    private static final String PENDING_INVITE = "Bạn có lời mời chưa chấp nhận, hãy mở link lời mời để tham gia";

    private final UserAccountRepository userAccountRepository;
    private final WorkspaceRepository workspaceRepository;
    private final MembershipRepository membershipRepository;
    private final PermissionRepository permissionRepository;
    private final PlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final CredentialsAuthProvider credentialsAuthProvider;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final AuditService auditService;
    private final PlatformAdminService platformAdminService;
    private final WorkspaceService workspaceService;

    public AuthServiceImpl(UserAccountRepository userAccountRepository,
                           WorkspaceRepository workspaceRepository,
                           MembershipRepository membershipRepository,
                           PermissionRepository permissionRepository,
                           PlanRepository planRepository,
                           SubscriptionRepository subscriptionRepository,
                           RefreshTokenRepository refreshTokenRepository,
                           PasswordEncoder passwordEncoder,
                           JwtUtil jwtUtil,
                           CredentialsAuthProvider credentialsAuthProvider,
                           GoogleTokenVerifier googleTokenVerifier,
                           AuditService auditService,
                           PlatformAdminService platformAdminService,
                           WorkspaceService workspaceService) {
        this.userAccountRepository = userAccountRepository;
        this.workspaceRepository = workspaceRepository;
        this.membershipRepository = membershipRepository;
        this.permissionRepository = permissionRepository;
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.credentialsAuthProvider = credentialsAuthProvider;
        this.googleTokenVerifier = googleTokenVerifier;
        this.auditService = auditService;
        this.platformAdminService = platformAdminService;
        this.workspaceService = workspaceService;
    }

    @Override
    @Transactional
    public AuthWithRefresh register(RegisterRequest request) {
        if (userAccountRepository.findByEmail(request.email()).isPresent()) {
            throw new ConflictException("Email da duoc su dung");
        }
        Membership membership = createAccount(
            request.email(),
            request.name(),
            passwordEncoder.encode(request.password()),
            null,
            request.workspaceName()
        );
        return issueTokens(membership);
    }

    @Override
    @Transactional
    public AuthWithRefresh login(LoginRequest request) {
        AuthResult result = credentialsAuthProvider.authenticate(
            Map.of("email", request.email(), "password", request.password())
        );
        return issueTokens(findActiveMembership(result.userId()));
    }

    @Override
    @Transactional
    public GoogleAuthResult loginWithGoogle(String idToken) {
        GoogleIdentity identity = googleTokenVerifier.verify(idToken);

        Optional<UserAccount> linkedUser = userAccountRepository.findByGoogleSub(identity.subject());
        if (linkedUser.isPresent()) {
            return new GoogleAuthResult(issueGoogleLogin(linkedUser.get()), false);
        }

        Optional<UserAccount> sameEmailUser = userAccountRepository.findByEmail(identity.email());
        if (sameEmailUser.isPresent()) {
            UserAccount user = sameEmailUser.get();
            if (user.getGoogleSub() != null) {
                throw new UnauthorizedException(GoogleTokenVerifier.INVALID_TOKEN_MESSAGE);
            }
            user.setGoogleSub(identity.subject());
            userAccountRepository.save(user);
            return new GoogleAuthResult(issueGoogleLogin(user), false);
        }

        String name = displayNameOf(identity);
        Membership membership = createAccount(
            identity.email(),
            name,
            null,
            identity.subject(),
            truncate(GOOGLE_WORKSPACE_PREFIX + name)
        );
        recordGoogleLogin(membership);
        return new GoogleAuthResult(issueTokens(membership), true);
    }

    @Override
    @Transactional
    public AuthWithRefresh refresh(String rawRefreshToken) {
        String tokenHash = hashToken(rawRefreshToken);

        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new BadRequestException("Invalid refresh token"));

        if (existing.getExpiresAt().isBefore(Instant.now())) {
            refreshTokenRepository.delete(existing);
            throw new BadRequestException("Refresh token expired");
        }

        UserAccount user = existing.getUser();
        Workspace workspace = existing.getWorkspace();

        refreshTokenRepository.delete(existing);

        Membership membership = membershipRepository.findByWorkspaceIdAndUserId(workspace.getId(), user.getId())
            .filter(value -> value.getStatus() == MemberStatus.ACTIVE)
            .orElseThrow(() -> new BadRequestException("Membership not found"));

        Subscription subscription = subscriptionRepository.findByWorkspaceId(workspace.getId())
            .orElse(null);
        Plan plan = subscription != null ? subscription.getPlan() : null;

        return buildAuthWithRefresh(user, workspace, membership.getRole().name().toLowerCase(), plan);
    }

    @Override
    @Transactional
    public void logout(UUID userId, UUID workspaceId) {
        refreshTokenRepository.deleteByUser_IdAndWorkspace_Id(userId, workspaceId);
    }

    private Membership createAccount(String email, String name, String passwordHash,
                                     String googleSub, String workspaceName) {
        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setName(name);
        user.setAvatarInitials(initialsOf(name));
        user.setPasswordHash(passwordHash);
        user.setGoogleSub(googleSub);
        user.setLastActiveAt(Instant.now());
        user = userAccountRepository.save(user);

        Workspace workspace = new Workspace();
        workspace.setName(workspaceName);
        workspace.setCreatedAt(Instant.now());
        workspace = workspaceRepository.save(workspace);

        Membership membership = new Membership();
        membership.setWorkspace(workspace);
        membership.setUser(user);
        membership.setRole(MemberRole.OWNER);
        membership.setStatus(MemberStatus.ACTIVE);
        membership.setCreatedAt(Instant.now());
        membership = membershipRepository.save(membership);

        for (PermissionModule module : PermissionModule.values()) {
            Permission permission = new Permission();
            permission.setMembership(membership);
            permission.setModule(module);
            permission.setCanView(true);
            permission.setCanEdit(true);
            permissionRepository.save(permission);
        }

        Plan standardPlan = planRepository.findByCode(DEFAULT_PLAN_CODE)
            .orElseThrow(() -> new BadRequestException("Default plan not found"));

        LocalDate now = LocalDate.now();
        Subscription subscription = new Subscription();
        subscription.setWorkspace(workspace);
        subscription.setPlan(standardPlan);
        subscription.setBillingCycle(BillingCycle.MONTHLY);
        subscription.setCurrentPeriodStart(now);
        subscription.setCurrentPeriodEnd(now.plusDays(30));
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setAiUsedCount(0);
        subscription.setAiQuotaResetDate(now.plusDays(30));
        subscriptionRepository.save(subscription);

        return membership;
    }

    private AuthWithRefresh issueGoogleLogin(UserAccount user) {
        Membership membership = findActiveMembership(user.getId());
        recordGoogleLogin(membership);
        return issueTokens(membership);
    }

    private Membership findActiveMembership(UUID userId) {
        List<Membership> active = membershipRepository.findByUserIdAndStatus(userId, MemberStatus.ACTIVE);
        if (!active.isEmpty()) {
            return active.stream().filter(membership -> membership.getRole() == MemberRole.OWNER).findFirst()
                .orElse(active.getFirst());
        }
        if (!membershipRepository.findByUserIdAndStatus(userId, MemberStatus.INVITED).isEmpty()) {
            throw new BadRequestException(PENDING_INVITE);
        }
        throw new BadRequestException("No workspace found for this user");
    }

    @Override
    @Transactional(readOnly = true)
    public InvitationResponse getInvitation(String token) {
        return workspaceService.getInvitation(token);
    }

    @Override
    @Transactional
    public AuthWithRefresh acceptInvitation(AcceptInvitationRequest request, UUID currentUserId) {
        AcceptedInvitation accepted = workspaceService.acceptInvitation(request, currentUserId);
        return issueTokens(membershipRepository.findByWorkspaceIdAndUserId(accepted.workspaceId(), accepted.userId())
            .orElseThrow(() -> new BadRequestException("Membership not found")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceInfo> workspaces(UUID userId) {
        return membershipRepository.findByUserIdAndStatus(userId, MemberStatus.ACTIVE).stream()
            .map(membership -> {
                Workspace workspace = membership.getWorkspace();
                Plan plan = subscriptionRepository.findByWorkspaceId(workspace.getId()).map(Subscription::getPlan)
                    .orElse(null);
                return new WorkspaceInfo(workspace.getId(), workspace.getName(), plan == null ? null : plan.getCode(),
                    plan == null ? null : plan.getName());
            })
            .toList();
    }

    @Override
    @Transactional
    public AuthWithRefresh switchWorkspace(UUID userId, UUID workspaceId) {
        Membership membership = membershipRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
            .filter(value -> value.getStatus() == MemberStatus.ACTIVE)
            .orElseThrow(() -> new ForbiddenException("Bạn không thuộc workspace này"));
        return issueTokens(membership);
    }

    private AuthWithRefresh issueTokens(Membership membership) {
        Workspace workspace = membership.getWorkspace();
        UserAccount user = membership.getUser();
        user.setLastActiveAt(Instant.now());
        userAccountRepository.save(user);

        Subscription subscription = subscriptionRepository.findByWorkspaceId(workspace.getId())
            .orElse(null);
        Plan plan = subscription != null ? subscription.getPlan() : null;

        return buildAuthWithRefresh(user, workspace, membership.getRole().name().toLowerCase(), plan);
    }

    private void recordGoogleLogin(Membership membership) {
        auditService.logAction(
            membership.getWorkspace().getId(),
            membership.getId(),
            ActionType.LOGIN,
            null,
            membership.getUser().getName() + GOOGLE_LOGIN_DESCRIPTION,
            null,
            null,
            null
        );
    }

    private AuthWithRefresh buildAuthWithRefresh(UserAccount user, Workspace workspace, String role, Plan plan) {
        String accessToken = jwtUtil.generateAccessToken(user.getId(), workspace.getId(), role);
        String rawRefreshToken = jwtUtil.generateRefreshToken();
        String refreshHash = hashToken(rawRefreshToken);

        RefreshToken rt = new RefreshToken();
        rt.setUser(user);
        rt.setWorkspace(workspace);
        rt.setTokenHash(refreshHash);
        rt.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        rt.setCreatedAt(Instant.now());
        refreshTokenRepository.save(rt);

        UserInfo userInfo = new UserInfo(user.getId(), user.getEmail(), user.getName(), user.getAvatarInitials(),
            platformAdminService.isPlatformAdmin(user.getEmail()));

        String planCode = plan != null ? plan.getCode() : null;
        String planName = plan != null ? plan.getName() : null;
        WorkspaceInfo workspaceInfo = new WorkspaceInfo(workspace.getId(), workspace.getName(), planCode, planName);

        AuthResponse response = new AuthResponse(accessToken, userInfo, workspaceInfo);
        return new AuthWithRefresh(response, rawRefreshToken);
    }

    private static String displayNameOf(GoogleIdentity identity) {
        String name = identity.name();
        if (name == null || name.isBlank()) {
            name = identity.email().substring(0, identity.email().indexOf('@'));
        }
        return truncate(name.trim());
    }

    private static String initialsOf(String name) {
        String trimmed = name.trim();
        return trimmed.substring(0, Math.min(2, trimmed.length())).toUpperCase();
    }

    private static String truncate(String value) {
        return value.length() <= MAX_NAME_LENGTH ? value : value.substring(0, MAX_NAME_LENGTH);
    }

    private String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
