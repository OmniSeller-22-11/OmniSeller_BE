package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.workspace.enums.PermissionModule;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

public interface PermissionEvaluator {

    Optional<WorkspaceAccess> current();

    boolean can(PermissionModule module, boolean edit);

    void require(PermissionModule module, boolean edit);

    boolean canSeeShop(UUID shopId);

    void requireShop(UUID shopId);

    void requireShops(Collection<UUID> shopIds);

    Optional<Set<UUID>> shopScope();

    <T> List<T> visible(List<T> items, Function<T, UUID> shopOf);
}
