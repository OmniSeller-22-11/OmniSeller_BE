package omniseller.omniseller_be.workspace;

import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionEvaluatorImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_A = UUID.randomUUID();
    private static final UUID SHOP_B = UUID.randomUUID();

    private final PermissionEvaluatorImpl evaluator = new PermissionEvaluatorImpl();

    @AfterEach
    void tearDown() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void systemCallsWithoutAccessSeeEverything() {
        assertThat(evaluator.visible(List.of(SHOP_A, SHOP_B), shop -> shop)).containsExactly(SHOP_A, SHOP_B);
        evaluator.require(PermissionModule.PRICE, true);
        assertThat(evaluator.shopScope()).isEmpty();
    }

    @Test
    void scopedStaffSeesOnlyAssignedShopsAndWorkspaceLevelItems() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(SHOP_A),
            Map.of(PermissionModule.PRODUCT, new WorkspaceAccess.Grant(true, true)));

        assertThat(evaluator.visible(java.util.Arrays.asList(SHOP_A, SHOP_B, null), shop -> shop))
            .containsExactly(SHOP_A, null);
        assertThatThrownBy(() -> evaluator.requireShop(SHOP_B)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> evaluator.require(PermissionModule.PRICE, true)).isInstanceOf(ForbiddenException.class);
        evaluator.require(PermissionModule.PRODUCT, true);
        assertThat(evaluator.shopScope()).contains(Set.of(SHOP_A));
    }

    @Test
    void ownersAreNeverScoped() {
        AccessFixtures.owner(WORKSPACE_ID, UUID.randomUUID());

        assertThat(evaluator.canSeeShop(SHOP_B)).isTrue();
        assertThat(evaluator.can(PermissionModule.SETTINGS, true)).isTrue();
        assertThat(evaluator.shopScope()).isEmpty();
    }
}
