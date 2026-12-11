package omniseller.omniseller_be.workspace;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.audit.service.AuditService;
import omniseller.omniseller_be.auth.entity.UserAccount;
import omniseller.omniseller_be.auth.repository.UserAccountRepository;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.AuditRecorder;
import omniseller.omniseller_be.common.service.EntitlementService;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.workspace.config.WorkspaceConfig;
import omniseller.omniseller_be.workspace.service.InvitationMailer;
import omniseller.omniseller_be.workspace.config.WorkspaceProperties;
import omniseller.omniseller_be.workspace.dto.AcceptedInvitation;
import omniseller.omniseller_be.workspace.dto.request.AcceptInvitationRequest;
import omniseller.omniseller_be.workspace.dto.request.InviteMemberRequest;
import omniseller.omniseller_be.workspace.dto.request.UpdatePermissionRequest;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse;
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
import omniseller.omniseller_be.workspace.service.implement.WorkspaceServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkspaceInvitationTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID OWNER_MEMBERSHIP = UUID.randomUUID();
    private static final UUID SHOP_A = UUID.randomUUID();
    private static final UUID SHOP_B = UUID.randomUUID();

    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final PermissionRepository permissions = mock(PermissionRepository.class);
    private final MembershipShopRepository membershipShops = mock(MembershipShopRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final EntitlementService entitlements = mock(EntitlementService.class);
    private final WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final ShopService shopService = mock(ShopService.class);
    private final AuditRecorder audit = mock(AuditRecorder.class);
    private final AuditService auditService = mock(AuditService.class);
    private final InvitationMailer mailer = mock(InvitationMailer.class);
    private final WorkspaceServiceImpl service = new WorkspaceServiceImpl(memberships, permissions, membershipShops,
        users, entitlements, workspaces, encoder, shopService, new PermissionEvaluatorImpl(), audit, auditService,
        WorkspaceConfig.load(new ObjectMapper()), new WorkspaceProperties("https://app.2211.vn", 7, 8), mailer);

    private final List<Permission> saved = new ArrayList<>();
    private final List<MembershipShop> savedShops = new ArrayList<>();
    private final Workspace workspace = new Workspace();
    private Membership stored;

    @BeforeEach
    void setUp() {
        workspace.setId(WORKSPACE_ID);
        workspace.setName("22.11 Creative");
        when(workspaces.findById(WORKSPACE_ID)).thenReturn(Optional.of(workspace));
        when(shopService.getShops(WORKSPACE_ID)).thenReturn(List.of(
            new ShopResponse(SHOP_A, "shopee", "Shopee Chính", null, "connected", null, 3, null),
            new ShopResponse(SHOP_B, "tiktok_shop", "TikTok", null, "connected", null, 2, null)));
        when(users.findByEmail(anyString())).thenReturn(Optional.empty());
        when(users.save(any())).thenAnswer(invocation -> {
            UserAccount user = invocation.getArgument(0);
            if (user.getId() == null) {
                user.setId(UUID.randomUUID());
            }
            return user;
        });
        when(encoder.encode(anyString())).thenAnswer(invocation -> "hash:" + invocation.getArgument(0));
        when(memberships.save(any())).thenAnswer(invocation -> {
            Membership membership = invocation.getArgument(0);
            if (membership.getId() == null) {
                membership.setId(UUID.randomUUID());
            }
            stored = membership;
            return membership;
        });
        when(permissions.save(any())).thenAnswer(invocation -> {
            saved.add(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        when(permissions.findByMembershipId(any())).thenAnswer(invocation -> List.copyOf(saved));
        when(membershipShops.save(any())).thenAnswer(invocation -> {
            savedShops.add(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        when(membershipShops.findByMembershipId(any())).thenAnswer(invocation -> List.copyOf(savedShops));
        AccessFixtures.owner(WORKSPACE_ID, OWNER_MEMBERSHIP);
    }

    @AfterEach
    void tearDown() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void ownerInviteCreatesAOneTimeLinkWithRoleTemplateAndShopScope() {
        MembershipResponse response = service.inviteMember(WORKSPACE_ID,
            new InviteMemberRequest("Lan@Example.com", MemberRole.STAFF, List.of(SHOP_A)));

        assertThat(response.status()).isEqualTo("invited");
        assertThat(response.inviteUrl()).startsWith("https://app.2211.vn/invite/");
        assertThat(response.allShops()).isFalse();
        assertThat(response.shopAccess()).extracting(MembershipResponse.ShopAccessInfo::shopName)
            .containsExactly("Shopee Chính");
        assertThat(response.permissions().pricing().edit()).isFalse();
        assertThat(response.permissions().products().edit()).isTrue();
        assertThat(response.permissions().settings().view()).isFalse();
        String token = response.inviteUrl().substring(response.inviteUrl().lastIndexOf('/') + 1);
        assertThat(stored.getInviteTokenHash()).hasSize(64).isNotEqualTo(token);
        assertThat(stored.getInviteExpiresAt()).isBetween(Instant.now().plus(6, ChronoUnit.DAYS),
            Instant.now().plus(8, ChronoUnit.DAYS));
        verify(audit).record(eq(WORKSPACE_ID), eq(ActionType.MEMBER), any(), eq("Mời thành viên lan@example.com"),
            any(), any());
    }

    @Test
    void inviteEmailCarriesTheLinkAndTheResponseSaysWhetherItWent() {
        when(mailer.send(any(), any(), any(), any(), any(), any(), any())).thenReturn(true, false);

        MembershipResponse sent = service.inviteMember(WORKSPACE_ID,
            new InviteMemberRequest("lan@example.com", MemberRole.STAFF, List.of()));

        verify(mailer).send(eq("lan@example.com"), any(), any(), eq("staff"), eq(sent.inviteUrl()),
            eq(stored.getInviteExpiresAt()), any());
        assertThat(sent.inviteEmailSent()).isTrue();
        when(memberships.findById(stored.getId())).thenReturn(Optional.of(stored));
        assertThat(service.resendInvite(WORKSPACE_ID, stored.getId()).inviteEmailSent()).isFalse();
    }

    @Test
    void onlyTheOwnerCanInviteOrChangePermissions() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(), Map.of());

        assertThatThrownBy(() -> service.inviteMember(WORKSPACE_ID,
            new InviteMemberRequest("x@example.com", MemberRole.STAFF, List.of())))
            .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.updatePermissions(WORKSPACE_ID, UUID.randomUUID(),
            new UpdatePermissionRequest(List.of(), null, null, null)))
            .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void newInviteeSetsAPasswordAndTheLinkCannotBeReused() {
        MembershipResponse response = service.inviteMember(WORKSPACE_ID,
            new InviteMemberRequest("lan@example.com", MemberRole.STAFF, List.of()));
        String token = response.inviteUrl().substring(response.inviteUrl().lastIndexOf('/') + 1);
        String hash = stored.getInviteTokenHash();
        when(memberships.findByInviteTokenHash(hash)).thenAnswer(invocation ->
            stored.getInviteTokenHash() == null ? Optional.empty() : Optional.of(stored));
        WorkspaceAccessHolder.clear();

        assertThatThrownBy(() -> service.acceptInvitation(new AcceptInvitationRequest(token, "Lan", "short"), null))
            .isInstanceOf(BadRequestException.class);
        AcceptedInvitation accepted = service.acceptInvitation(
            new AcceptInvitationRequest(token, "Lan Nguyễn", "matkhau123"), null);

        assertThat(accepted.workspaceId()).isEqualTo(WORKSPACE_ID);
        assertThat(stored.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(stored.getUser().getPasswordHash()).isEqualTo("hash:matkhau123");
        assertThat(stored.getInviteTokenHash()).isNull();
        assertThatThrownBy(() -> service.acceptInvitation(new AcceptInvitationRequest(token, "Lan", "matkhau123"), null))
            .isInstanceOf(BadRequestException.class);
        verify(auditService).logAction(eq(WORKSPACE_ID), eq(stored.getId()), eq(ActionType.MEMBER), any(), any(), any(),
            any(), any());
    }

    @Test
    void expiredOrForeignInvitesAreRejected() {
        MembershipResponse response = service.inviteMember(WORKSPACE_ID,
            new InviteMemberRequest("lan@example.com", MemberRole.MANAGER, List.of()));
        String token = response.inviteUrl().substring(response.inviteUrl().lastIndexOf('/') + 1);
        when(memberships.findByInviteTokenHash(stored.getInviteTokenHash())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.acceptInvitation(new AcceptInvitationRequest(token, null, null),
            UUID.randomUUID())).isInstanceOf(ForbiddenException.class);
        stored.setInviteExpiresAt(Instant.now().minusSeconds(60));
        assertThat(service.getInvitation(token).expired()).isTrue();
        assertThatThrownBy(() -> service.acceptInvitation(new AcceptInvitationRequest(token, "Lan", "matkhau123"), null))
            .isInstanceOf(BadRequestException.class);
    }

    @Test
    void permissionChangesAreAuditedWithBeforeAndAfter() {
        MembershipResponse invited = service.inviteMember(WORKSPACE_ID,
            new InviteMemberRequest("lan@example.com", MemberRole.STAFF, List.of()));
        when(memberships.findById(invited.id())).thenReturn(Optional.of(stored));
        when(permissions.findByMembershipIdAndModule(invited.id(), PermissionModule.PRICE)).thenAnswer(invocation ->
            saved.stream().filter(permission -> permission.getModule() == PermissionModule.PRICE).findFirst());

        MembershipResponse updated = service.updatePermissions(WORKSPACE_ID, invited.id(), new UpdatePermissionRequest(
            List.of(new UpdatePermissionRequest.PermissionEntry(PermissionModule.PRICE, true, true)), null, false,
            List.of(SHOP_B)));

        assertThat(updated.permissions().pricing().edit()).isTrue();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> before = ArgumentCaptor.forClass(Map.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> after = ArgumentCaptor.forClass(Map.class);
        verify(audit).record(eq(WORKSPACE_ID), eq(ActionType.PERMISSION), any(), eq("Đổi quyền của lan@example.com"),
            before.capture(), after.capture());
        assertThat(((Map<?, ?>) before.getValue().get("permissions")).get("price")).isEqualTo("view");
        assertThat(((Map<?, ?>) after.getValue().get("permissions")).get("price")).isEqualTo("edit");
        assertThat(before.getValue().get("allShops")).isEqualTo(true);
        assertThat(after.getValue().get("allShops")).isEqualTo(false);
    }
}
