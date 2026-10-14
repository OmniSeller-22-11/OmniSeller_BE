package omniseller.omniseller_be.workspace.service.implement;

import omniseller.omniseller_be.auth.entity.UserAccount;
import omniseller.omniseller_be.auth.repository.UserAccountRepository;
import omniseller.omniseller_be.billing.entity.Subscription;
import omniseller.omniseller_be.billing.repository.SubscriptionRepository;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.workspace.dto.request.InviteMemberRequest;
import omniseller.omniseller_be.workspace.dto.request.UpdatePermissionRequest;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse.PermissionSet;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse.PermissionSet.PermEntry;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse.ShopAccessInfo;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.entity.Permission;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.MemberStatus;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import omniseller.omniseller_be.workspace.repository.PermissionRepository;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import omniseller.omniseller_be.workspace.service.WorkspaceService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class WorkspaceServiceImpl implements WorkspaceService {

    private final MembershipRepository membershipRepository;
    private final PermissionRepository permissionRepository;
    private final UserAccountRepository userAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final WorkspaceRepository workspaceRepository;
    private final PasswordEncoder passwordEncoder;

    public WorkspaceServiceImpl(MembershipRepository membershipRepository,
                                PermissionRepository permissionRepository,
                                UserAccountRepository userAccountRepository,
                                SubscriptionRepository subscriptionRepository,
                                WorkspaceRepository workspaceRepository,
                                PasswordEncoder passwordEncoder) {
        this.membershipRepository = membershipRepository;
        this.permissionRepository = permissionRepository;
        this.userAccountRepository = userAccountRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.workspaceRepository = workspaceRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MembershipResponse> getMembers(UUID workspaceId) {
        List<Membership> memberships = membershipRepository.findByWorkspaceId(workspaceId);
        return memberships.stream().map(this::toResponse).toList();
    }

    @Override
    public MembershipResponse inviteMember(UUID workspaceId, InviteMemberRequest request) {
        if (request.role() == MemberRole.OWNER) {
            throw new BadRequestException("Cannot invite with OWNER role");
        }

        Subscription sub = subscriptionRepository.findByWorkspaceId(workspaceId)
            .orElseThrow(() -> new NotFoundException("Subscription not found"));

        short maxStaff = sub.getPlan().getMaxStaff();
        if (maxStaff != -1) {
            long currentCount = membershipRepository.countByWorkspaceId(workspaceId);
            if (currentCount >= maxStaff + 1) {
                throw new BadRequestException("Đã đạt giới hạn nhân viên của gói hiện tại (" + maxStaff + ")");
            }
        }

        membershipRepository.findByWorkspaceIdAndUserId(workspaceId,
            userAccountRepository.findByEmail(request.email()).map(UserAccount::getId).orElse(null))
            .ifPresent(m -> { throw new BadRequestException("Thành viên đã tồn tại trong workspace"); });

        UserAccount user = userAccountRepository.findByEmail(request.email())
            .orElseGet(() -> {
                UserAccount newUser = new UserAccount();
                newUser.setEmail(request.email());
                newUser.setName(request.email().split("@")[0]);
                newUser.setAvatarInitials(request.email().substring(0, 2).toUpperCase());
                newUser.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
                return userAccountRepository.save(newUser);
            });

        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));

        Membership membership = new Membership();
        membership.setWorkspace(workspace);
        membership.setUser(user);
        membership.setRole(request.role());
        membership.setStatus(MemberStatus.INVITED);
        membership.setInviteExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        membership.setCreatedAt(Instant.now());
        membership = membershipRepository.save(membership);

        createDefaultPermissions(membership);

        return toResponse(membership);
    }

    @Override
    public void updatePermissions(UUID workspaceId, UUID membershipId, UpdatePermissionRequest request) {
        Membership membership = membershipRepository.findById(membershipId)
            .orElseThrow(() -> new NotFoundException("Membership not found"));
        if (!membership.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Membership not found in this workspace");
        }

        for (UpdatePermissionRequest.PermissionEntry entry : request.permissions()) {
            Permission perm = permissionRepository.findByMembershipIdAndModule(membershipId, entry.module())
                .orElseGet(() -> {
                    Permission p = new Permission();
                    p.setMembership(membership);
                    p.setModule(entry.module());
                    return p;
                });
            perm.setCanView(entry.canView());
            perm.setCanEdit(entry.canEdit());
            permissionRepository.save(perm);
        }
    }

    @Override
    public void removeMember(UUID workspaceId, UUID membershipId) {
        Membership membership = membershipRepository.findById(membershipId)
            .orElseThrow(() -> new NotFoundException("Membership not found"));
        if (!membership.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Membership not found in this workspace");
        }
        if (membership.getRole() == MemberRole.OWNER) {
            throw new ForbiddenException("Cannot remove workspace owner");
        }
        permissionRepository.deleteByMembershipId(membershipId);
        membershipRepository.delete(membership);
    }

    private void createDefaultPermissions(Membership membership) {
        for (PermissionModule module : PermissionModule.values()) {
            Permission perm = new Permission();
            perm.setMembership(membership);
            perm.setModule(module);
            perm.setCanView(true);
            perm.setCanEdit(false);
            permissionRepository.save(perm);
        }
    }

    private MembershipResponse toResponse(Membership membership) {
        UserAccount user = membership.getUser();
        List<Permission> permissions = permissionRepository.findByMembershipId(membership.getId());

        PermEntry products = new PermEntry(false, false);
        PermEntry stores = new PermEntry(false, false);
        PermEntry aiTasks = new PermEntry(false, false);
        PermEntry settings = new PermEntry(false, false);

        for (Permission p : permissions) {
            PermEntry entry = new PermEntry(p.isCanView(), p.isCanEdit());
            switch (p.getModule()) {
                case PRODUCT -> products = entry;
                case SHOP -> stores = entry;
                case TASK_AI -> aiTasks = entry;
                case SETTINGS -> settings = entry;
            }
        }

        String lastActive = null;
        if (user.getLastActiveAt() != null) {
            lastActive = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                .withZone(ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(user.getLastActiveAt());
        }

        return new MembershipResponse(
            membership.getId(),
            user.getName(),
            user.getEmail(),
            user.getAvatarInitials(),
            membership.getRole().name().toLowerCase(),
            membership.getStatus().name().toLowerCase(),
            lastActive,
            List.of(),
            new PermissionSet(products, stores, aiTasks, settings)
        );
    }
}
