package omniseller.omniseller_be.workspace.service.implement;

import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.auth.entity.UserAccount;
import omniseller.omniseller_be.auth.repository.UserAccountRepository;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.service.AuditRecorder;
import omniseller.omniseller_be.common.service.EntitlementService;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.config.RoleTemplates;
import omniseller.omniseller_be.workspace.config.WorkspaceProperties;
import omniseller.omniseller_be.workspace.dto.AcceptedInvitation;
import omniseller.omniseller_be.workspace.dto.request.AcceptInvitationRequest;
import omniseller.omniseller_be.workspace.dto.request.InviteMemberRequest;
import omniseller.omniseller_be.workspace.dto.request.UpdatePermissionRequest;
import omniseller.omniseller_be.workspace.dto.response.InvitationResponse;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse.PermissionSet;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse.PermissionSet.PermEntry;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse.ShopAccessInfo;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.entity.MembershipShop;
import omniseller.omniseller_be.workspace.entity.Permission;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.MemberStatus;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import omniseller.omniseller_be.workspace.repository.MembershipShopRepository;
import omniseller.omniseller_be.workspace.repository.PermissionRepository;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import omniseller.omniseller_be.workspace.service.InvitationMailer;
import omniseller.omniseller_be.workspace.service.WorkspaceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class WorkspaceServiceImpl implements WorkspaceService {

    private static final String OWNER_ONLY = "Chỉ chủ workspace được mời, đổi quyền hoặc xoá thành viên";
    private static final String MEMBER_NOT_FOUND = "Membership not found";
    private static final String INVALID_INVITE = "Lời mời không hợp lệ hoặc đã được dùng";
    private static final String EXPIRED_INVITE = "Lời mời đã hết hạn, nhờ chủ shop gửi lại lời mời mới";
    private static final String OTHER_EMAIL = "Lời mời này dành cho email khác, hãy đăng nhập bằng email được mời";
    private static final String LOGIN_REQUIRED = "Email này đã có tài khoản, hãy đăng nhập rồi mở lại lời mời";
    private static final String PASSWORD_REQUIRED = "Hãy đặt tên và mật khẩu ít nhất %d ký tự";
    private static final String UNKNOWN_SHOP = "Gian hàng không thuộc workspace này";
    private static final String NO_SHOP = "Hãy chọn ít nhất một gian hàng hoặc cho phép tất cả gian hàng";
    private static final String INVITE_PATH = "/invite/";
    private static final String MEMBER_INVITED = "Mời thành viên ";
    private static final String MEMBER_REINVITED = "Gửi lại lời mời cho ";
    private static final String MEMBER_ACCEPTED = "Chấp nhận lời mời vào workspace";
    private static final String MEMBER_REMOVED = "Xoá thành viên ";
    private static final String PERMISSION_CHANGED = "Đổi quyền của ";
    private static final DateTimeFormatter LAST_ACTIVE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final int TOKEN_BYTES = 32;

    private final MembershipRepository membershipRepository;
    private final PermissionRepository permissionRepository;
    private final MembershipShopRepository membershipShopRepository;
    private final UserAccountRepository userAccountRepository;
    private final EntitlementService entitlementService;
    private final WorkspaceRepository workspaceRepository;
    private final PasswordEncoder passwordEncoder;
    private final ShopService shopService;
    private final PermissionEvaluator permissionEvaluator;
    private final AuditRecorder auditRecorder;
    private final AuditService auditService;
    private final RoleTemplates roleTemplates;
    private final WorkspaceProperties properties;
    private final InvitationMailer invitationMailer;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public WorkspaceServiceImpl(MembershipRepository membershipRepository,
                                PermissionRepository permissionRepository,
                                MembershipShopRepository membershipShopRepository,
                                UserAccountRepository userAccountRepository,
                                EntitlementService entitlementService,
                                WorkspaceRepository workspaceRepository,
                                PasswordEncoder passwordEncoder,
                                ShopService shopService,
                                PermissionEvaluator permissionEvaluator,
                                AuditRecorder auditRecorder,
                                AuditService auditService,
                                RoleTemplates roleTemplates,
                                WorkspaceProperties properties,
                                InvitationMailer invitationMailer) {
        this.membershipRepository = membershipRepository;
        this.permissionRepository = permissionRepository;
        this.membershipShopRepository = membershipShopRepository;
        this.userAccountRepository = userAccountRepository;
        this.entitlementService = entitlementService;
        this.workspaceRepository = workspaceRepository;
        this.passwordEncoder = passwordEncoder;
        this.shopService = shopService;
        this.permissionEvaluator = permissionEvaluator;
        this.auditRecorder = auditRecorder;
        this.auditService = auditService;
        this.roleTemplates = roleTemplates;
        this.properties = properties;
        this.invitationMailer = invitationMailer;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MembershipResponse> getMembers(UUID workspaceId) {
        Map<UUID, ShopResponse> shops = shops(workspaceId);
        return membershipRepository.findByWorkspaceId(workspaceId).stream()
            .map(membership -> toResponse(membership, shops, null))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> ownerEmails(UUID workspaceId) {
        return membershipRepository.findByWorkspaceId(workspaceId).stream()
            .filter(membership -> membership.getRole() == MemberRole.OWNER)
            .filter(membership -> membership.getStatus() == MemberStatus.ACTIVE)
            .map(membership -> membership.getUser().getEmail())
            .filter(email -> email != null && !email.isBlank())
            .toList();
    }

    @Override
    public MembershipResponse inviteMember(UUID workspaceId, InviteMemberRequest request) {
        requireOwner();
        if (request.role() == MemberRole.OWNER) {
            throw new BadRequestException("Cannot invite with OWNER role");
        }
        entitlementService.requireStaffCapacity(workspaceId, membershipRepository.countByWorkspaceId(workspaceId) - 1);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        membershipRepository.findByWorkspaceIdAndUserId(workspaceId,
                userAccountRepository.findByEmail(email).map(UserAccount::getId).orElse(null))
            .ifPresent(existing -> {
                throw new BadRequestException("Thành viên đã tồn tại trong workspace");
            });
        Map<UUID, ShopResponse> shops = shops(workspaceId);
        Set<UUID> shopIds = validShops(request.shopIds(), shops);
        UserAccount user = userAccountRepository.findByEmail(email).orElseGet(() -> placeholder(email));
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));

        Membership membership = new Membership();
        membership.setWorkspace(workspace);
        membership.setUser(user);
        membership.setRole(request.role());
        membership.setStatus(MemberStatus.INVITED);
        membership.setAllShops(shopIds.isEmpty());
        membership.setInvitedBy(permissionEvaluator.current().map(WorkspaceAccess::membershipId).orElse(null));
        membership.setCreatedAt(Instant.now());
        String token = issueToken(membership);
        membership = membershipRepository.save(membership);
        saveShops(membership.getId(), shopIds);
        applyRoleTemplate(membership);

        MembershipResponse response = mail(toResponse(membership, shops, token), membership, workspace);
        auditRecorder.record(workspaceId, ActionType.MEMBER, null, MEMBER_INVITED + email, null, state(response));
        return response;
    }

    @Override
    public MembershipResponse resendInvite(UUID workspaceId, UUID membershipId) {
        requireOwner();
        Membership membership = find(workspaceId, membershipId);
        if (membership.getStatus() != MemberStatus.INVITED) {
            throw new BadRequestException("Thành viên đã tham gia workspace");
        }
        String token = issueToken(membership);
        membershipRepository.save(membership);
        MembershipResponse response = mail(toResponse(membership, shops(workspaceId), token), membership,
            membership.getWorkspace());
        auditRecorder.record(workspaceId, ActionType.MEMBER, null, MEMBER_REINVITED + response.email(), null, null);
        return response;
    }

    @Override
    public MembershipResponse updatePermissions(UUID workspaceId, UUID membershipId, UpdatePermissionRequest request) {
        requireOwner();
        Membership membership = find(workspaceId, membershipId);
        if (membership.getRole() == MemberRole.OWNER) {
            throw new ForbiddenException("Không đổi quyền của chủ workspace");
        }
        Map<UUID, ShopResponse> shops = shops(workspaceId);
        Map<String, Object> before = state(toResponse(membership, shops, null));
        if (request.role() != null) {
            if (request.role() == MemberRole.OWNER) {
                throw new BadRequestException("Không chuyển thành viên thành chủ workspace");
            }
            membership.setRole(request.role());
        }
        if (request.allShops() != null || request.shopIds() != null) {
            boolean allShops = Boolean.TRUE.equals(request.allShops());
            Set<UUID> shopIds = allShops ? Set.of() : validShops(request.shopIds(), shops);
            if (!allShops && shopIds.isEmpty()) {
                throw new BadRequestException(NO_SHOP);
            }
            membership.setAllShops(allShops);
            membershipShopRepository.deleteByMembershipId(membershipId);
            membershipShopRepository.flush();
            saveShops(membershipId, shopIds);
        }
        membershipRepository.save(membership);
        if (request.permissions() != null) {
            for (UpdatePermissionRequest.PermissionEntry entry : request.permissions()) {
                Permission permission = permissionRepository.findByMembershipIdAndModule(membershipId, entry.module())
                    .orElseGet(() -> newPermission(membership, entry.module()));
                permission.setCanView(entry.canView() || entry.canEdit());
                permission.setCanEdit(entry.canEdit());
                permissionRepository.save(permission);
            }
        }
        MembershipResponse response = toResponse(membership, shops, null);
        Map<String, Object> after = state(response);
        if (!before.equals(after)) {
            auditRecorder.record(workspaceId, ActionType.PERMISSION, null, PERMISSION_CHANGED + response.email(),
                before, after);
        }
        return response;
    }

    @Override
    public void removeMember(UUID workspaceId, UUID membershipId) {
        requireOwner();
        Membership membership = find(workspaceId, membershipId);
        if (membership.getRole() == MemberRole.OWNER) {
            throw new ForbiddenException("Cannot remove workspace owner");
        }
        Map<String, Object> before = state(toResponse(membership, shops(workspaceId), null));
        permissionRepository.deleteByMembershipId(membershipId);
        membershipShopRepository.deleteByMembershipId(membershipId);
        membershipRepository.delete(membership);
        auditRecorder.record(workspaceId, ActionType.MEMBER, null, MEMBER_REMOVED + membership.getUser().getEmail(),
            before, null);
    }

    @Override
    @Transactional(readOnly = true)
    public InvitationResponse getInvitation(String token) {
        Membership membership = byToken(token);
        String inviter = membership.getInvitedBy() == null ? null
            : membershipRepository.findById(membership.getInvitedBy()).map(m -> m.getUser().getName()).orElse(null);
        return new InvitationResponse(membership.getWorkspace().getName(), membership.getUser().getEmail(),
            membership.getRole().toJson(), inviter, membership.getInviteExpiresAt(), expired(membership),
            membership.getUser().getLastActiveAt() == null);
    }

    @Override
    public AcceptedInvitation acceptInvitation(AcceptInvitationRequest request, UUID currentUserId) {
        Membership membership = byToken(request.token());
        if (expired(membership)) {
            throw new BadRequestException(EXPIRED_INVITE);
        }
        UserAccount user = membership.getUser();
        if (currentUserId != null) {
            if (!currentUserId.equals(user.getId())) {
                throw new ForbiddenException(OTHER_EMAIL);
            }
        } else {
            if (user.getLastActiveAt() != null) {
                throw new BadRequestException(LOGIN_REQUIRED);
            }
            String password = request.password() == null ? "" : request.password();
            String name = request.name() == null ? "" : request.name().trim();
            if (password.length() < properties.minPasswordLength() || name.isEmpty()) {
                throw new BadRequestException(PASSWORD_REQUIRED.formatted(properties.minPasswordLength()));
            }
            user.setName(name);
            user.setAvatarInitials(name.substring(0, Math.min(2, name.length())).toUpperCase(Locale.ROOT));
            user.setPasswordHash(passwordEncoder.encode(password));
            userAccountRepository.save(user);
        }
        membership.setStatus(MemberStatus.ACTIVE);
        membership.setAcceptedAt(Instant.now());
        membership.setInviteTokenHash(null);
        membership.setInviteExpiresAt(null);
        membershipRepository.save(membership);
        UUID workspaceId = membership.getWorkspace().getId();
        auditService.logAction(workspaceId, membership.getId(), ActionType.MEMBER, null, MEMBER_ACCEPTED, null,
            Map.of("email", user.getEmail(), "role", membership.getRole().toJson()), null);
        return new AcceptedInvitation(user.getId(), workspaceId);
    }

    private void requireOwner() {
        if (!permissionEvaluator.current().map(WorkspaceAccess::owner).orElse(true)) {
            throw new ForbiddenException(OWNER_ONLY);
        }
    }

    private Membership find(UUID workspaceId, UUID membershipId) {
        Membership membership = membershipRepository.findById(membershipId)
            .orElseThrow(() -> new NotFoundException(MEMBER_NOT_FOUND));
        if (!membership.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Membership not found in this workspace");
        }
        return membership;
    }

    private Membership byToken(String token) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException(INVALID_INVITE);
        }
        Membership membership = membershipRepository.findByInviteTokenHash(hash(token))
            .orElseThrow(() -> new BadRequestException(INVALID_INVITE));
        if (membership.getStatus() != MemberStatus.INVITED) {
            throw new BadRequestException(INVALID_INVITE);
        }
        return membership;
    }

    private static boolean expired(Membership membership) {
        return membership.getInviteExpiresAt() == null || membership.getInviteExpiresAt().isBefore(Instant.now());
    }

    private String issueToken(Membership membership) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        membership.setInviteTokenHash(hash(token));
        membership.setInviteExpiresAt(Instant.now().plus(properties.inviteTtlDays(), ChronoUnit.DAYS));
        return token;
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private UserAccount placeholder(String email) {
        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setName(email.split("@")[0]);
        user.setAvatarInitials(email.substring(0, Math.min(2, email.length())).toUpperCase(Locale.ROOT));
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        return userAccountRepository.save(user);
    }

    private Map<UUID, ShopResponse> shops(UUID workspaceId) {
        return shopService.getShops(workspaceId).stream()
            .collect(Collectors.toMap(ShopResponse::id, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    private static Set<UUID> validShops(List<UUID> requested, Map<UUID, ShopResponse> shops) {
        Set<UUID> shopIds = new LinkedHashSet<>(requested == null ? List.of() : requested);
        if (!shops.keySet().containsAll(shopIds)) {
            throw new BadRequestException(UNKNOWN_SHOP);
        }
        return shopIds;
    }

    private void saveShops(UUID membershipId, Set<UUID> shopIds) {
        shopIds.forEach(shopId -> membershipShopRepository.save(new MembershipShop(membershipId, shopId)));
    }

    private void applyRoleTemplate(Membership membership) {
        Map<PermissionModule, RoleTemplates.Grant> template = roleTemplates.forRole(membership.getRole());
        for (PermissionModule module : PermissionModule.values()) {
            RoleTemplates.Grant grant = template.getOrDefault(module, new RoleTemplates.Grant(false, false));
            Permission permission = newPermission(membership, module);
            permission.setCanView(grant.view() || grant.edit());
            permission.setCanEdit(grant.edit());
            permissionRepository.save(permission);
        }
    }

    private MembershipResponse mail(MembershipResponse response, Membership membership, Workspace workspace) {
        String inviter = permissionEvaluator.current()
            .flatMap(access -> membershipRepository.findById(access.membershipId()))
            .map(owner -> owner.getUser().getName())
            .orElse(null);
        boolean sent = invitationMailer.send(response.email(), inviter, workspace.getName(), response.role(),
            response.inviteUrl(), membership.getInviteExpiresAt(),
            "invite-" + membership.getId() + "-" + membership.getInviteTokenHash().substring(0, 16));
        return response.withInviteEmailSent(sent);
    }

    private static Permission newPermission(Membership membership, PermissionModule module) {
        Permission permission = new Permission();
        permission.setMembership(membership);
        permission.setModule(module);
        return permission;
    }

    private MembershipResponse toResponse(Membership membership, Map<UUID, ShopResponse> shops, String token) {
        UserAccount user = membership.getUser();
        Map<PermissionModule, PermEntry> grants = new EnumMap<>(PermissionModule.class);
        boolean owner = membership.getRole() == MemberRole.OWNER;
        for (PermissionModule module : PermissionModule.values()) {
            grants.put(module, new PermEntry(owner, owner));
        }
        if (!owner) {
            for (Permission permission : permissionRepository.findByMembershipId(membership.getId())) {
                grants.put(permission.getModule(), new PermEntry(permission.isCanView(), permission.isCanEdit()));
            }
        }
        List<ShopAccessInfo> access = new ArrayList<>();
        if (!owner && !membership.isAllShops()) {
            for (MembershipShop link : membershipShopRepository.findByMembershipId(membership.getId())) {
                ShopResponse shop = shops.get(link.getShopId());
                if (shop != null) {
                    access.add(new ShopAccessInfo(shop.id(), shop.shopName(), shop.channel()));
                }
            }
        }
        return new MembershipResponse(
            membership.getId(),
            user.getName(),
            user.getEmail(),
            user.getAvatarInitials(),
            membership.getRole().toJson(),
            membership.getStatus().toJson(),
            user.getLastActiveAt() == null ? null : LAST_ACTIVE.format(user.getLastActiveAt()),
            owner || membership.isAllShops(),
            access,
            new PermissionSet(grants.get(PermissionModule.PRODUCT), grants.get(PermissionModule.PRICE),
                grants.get(PermissionModule.ADS), grants.get(PermissionModule.PROMOTION),
                grants.get(PermissionModule.REPORT), grants.get(PermissionModule.SHOP),
                grants.get(PermissionModule.TASK_AI), grants.get(PermissionModule.SETTINGS)),
            membership.getStatus() == MemberStatus.INVITED ? membership.getInviteExpiresAt() : null,
            token == null ? null : properties.frontendUrl() + INVITE_PATH + token,
            null);
    }

    private static Map<String, Object> state(MembershipResponse response) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("role", response.role());
        state.put("allShops", response.allShops());
        state.put("shops", response.shopAccess().stream().map(ShopAccessInfo::shopName).toList());
        Map<String, Object> modules = new LinkedHashMap<>();
        PermissionSet set = response.permissions();
        modules.put("product", grant(set.products()));
        modules.put("price", grant(set.pricing()));
        modules.put("ads", grant(set.ads()));
        modules.put("promotion", grant(set.promotions()));
        modules.put("report", grant(set.reports()));
        modules.put("shop", grant(set.stores()));
        modules.put("task_ai", grant(set.aiTasks()));
        modules.put("settings", grant(set.settings()));
        state.put("permissions", modules);
        return state;
    }

    private static String grant(PermEntry entry) {
        return entry.edit() ? "edit" : entry.view() ? "view" : "none";
    }
}
