package omniseller.omniseller_be.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.repository.AiInteractionRepository;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.security.WorkspaceAuthorizationFilter;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.entity.MembershipShop;
import omniseller.omniseller_be.workspace.entity.Permission;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.MemberStatus;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import omniseller.omniseller_be.workspace.repository.MembershipShopRepository;
import omniseller.omniseller_be.workspace.repository.PermissionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WorkspaceAuthorizationFilterTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID MEMBERSHIP_ID = UUID.randomUUID();
    private static final UUID SHOP_A = UUID.randomUUID();
    private static final UUID SHOP_B = UUID.randomUUID();

    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final PermissionRepository permissions = mock(PermissionRepository.class);
    private final MembershipShopRepository shops = mock(MembershipShopRepository.class);
    private final WorkspaceAuthorizationFilter filter = new WorkspaceAuthorizationFilter(memberships, permissions,
        mock(AiInteractionRepository.class), mock(AiReminderRepository.class), shops,
        new ObjectMapper().findAndRegisterModules());
    private final Membership staff = new Membership();

    @BeforeEach
    void setUp() {
        staff.setId(MEMBERSHIP_ID);
        staff.setRole(MemberRole.STAFF);
        staff.setStatus(MemberStatus.ACTIVE);
        staff.setAllShops(false);
        when(memberships.findByWorkspaceIdAndUserId(WORKSPACE_ID, USER_ID)).thenReturn(Optional.of(staff));
        List<Permission> grants = new ArrayList<>();
        grants.add(permission(PermissionModule.PRODUCT, true, true));
        grants.add(permission(PermissionModule.PRICE, true, false));
        grants.add(permission(PermissionModule.SHOP, true, false));
        grants.add(permission(PermissionModule.TASK_AI, true, true));
        when(permissions.findByMembershipId(MEMBERSHIP_ID)).thenReturn(grants);
        when(shops.findByMembershipId(MEMBERSHIP_ID)).thenReturn(List.of(new MembershipShop(MEMBERSHIP_ID, SHOP_A)));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            new JwtClaims(USER_ID, WORKSPACE_ID, "staff"), null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void staffWithoutPriceEditGets403OnThePricingApi() throws Exception {
        MockHttpServletResponse response = run("PUT", "/api/workspaces/" + WORKSPACE_ID + "/cost-profiles", null);

        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void staffCanReadPricesAndEditProducts() throws Exception {
        assertThat(run("GET", "/api/workspaces/" + WORKSPACE_ID + "/pricing/cost-profiles", null).getStatus())
            .isEqualTo(200);
        assertThat(run("PUT", "/api/workspaces/" + WORKSPACE_ID + "/products/" + UUID.randomUUID(), null).getStatus())
            .isEqualTo(200);
    }

    @Test
    void staffWhoAskAiSeeTheirQuotaButNotTheBillingDetails() throws Exception {
        assertThat(run("GET", "/api/workspaces/" + WORKSPACE_ID + "/usage/ai", null).getStatus()).isEqualTo(200);
        assertThat(run("GET", "/api/workspaces/" + WORKSPACE_ID + "/subscription", null).getStatus()).isEqualTo(403);
    }

    @Test
    void staffAssignedShopACannotReachShopBByPathOrQuery() throws Exception {
        assertThat(run("GET", "/api/workspaces/" + WORKSPACE_ID + "/shops/" + SHOP_B + "/sync-jobs", null).getStatus())
            .isEqualTo(403);
        assertThat(run("GET", "/api/workspaces/" + WORKSPACE_ID + "/orders/report-breakdown", SHOP_B).getStatus())
            .isEqualTo(403);
        assertThat(run("GET", "/api/workspaces/" + WORKSPACE_ID + "/shops/" + SHOP_A + "/sync-jobs", null).getStatus())
            .isEqualTo(200);
    }

    @Test
    void exposesTheAccessDuringTheRequestAndClearsItAfter() throws Exception {
        AtomicReference<WorkspaceAccess> seen = new AtomicReference<>();
        MockHttpServletRequest request = new MockHttpServletRequest("GET",
            "/api/workspaces/" + WORKSPACE_ID + "/products");
        filter.doFilter(request, new MockHttpServletResponse(),
            (req, res) -> seen.set(WorkspaceAccessHolder.get().orElse(null)));

        assertThat(seen.get()).isNotNull();
        assertThat(seen.get().shopIds()).containsExactly(SHOP_A);
        assertThat(seen.get().can(PermissionModule.PRICE, true)).isFalse();
        assertThat(WorkspaceAccessHolder.get()).isEmpty();
    }

    @Test
    void invitedMembersAreDenied() throws Exception {
        staff.setStatus(MemberStatus.INVITED);

        assertThat(run("GET", "/api/workspaces/" + WORKSPACE_ID + "/products", null).getStatus()).isEqualTo(403);
    }

    private MockHttpServletResponse run(String method, String uri, UUID shopParam) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        if (shopParam != null) {
            request.setParameter("shopId", shopParam.toString());
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> {
        });
        return response;
    }

    private Permission permission(PermissionModule module, boolean view, boolean edit) {
        Permission permission = new Permission();
        permission.setMembership(staff);
        permission.setModule(module);
        permission.setCanView(view);
        permission.setCanEdit(edit);
        return permission;
    }
}
