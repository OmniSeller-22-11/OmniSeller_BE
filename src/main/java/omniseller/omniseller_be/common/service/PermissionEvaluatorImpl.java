package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

@Service
public class PermissionEvaluatorImpl implements PermissionEvaluator {

    private static final String MODULE_DENIED = "Bạn chưa được cấp quyền %s cho mục này";
    private static final String SHOP_DENIED = "Bạn không được giao gian hàng này";
    private static final String VIEW = "xem";
    private static final String EDIT = "sửa";

    @Override
    public Optional<WorkspaceAccess> current() {
        return WorkspaceAccessHolder.get();
    }

    @Override
    public boolean can(PermissionModule module, boolean edit) {
        return current().map(access -> access.can(module, edit)).orElse(true);
    }

    @Override
    public void require(PermissionModule module, boolean edit) {
        if (!can(module, edit)) {
            throw new ForbiddenException(MODULE_DENIED.formatted(edit ? EDIT : VIEW));
        }
    }

    @Override
    public boolean canSeeShop(UUID shopId) {
        return current().map(access -> access.canSeeShop(shopId)).orElse(true);
    }

    @Override
    public void requireShop(UUID shopId) {
        if (shopId != null && !canSeeShop(shopId)) {
            throw new ForbiddenException(SHOP_DENIED);
        }
    }

    @Override
    public void requireShops(Collection<UUID> shopIds) {
        if (shopIds != null) {
            shopIds.forEach(this::requireShop);
        }
    }

    @Override
    public Optional<Set<UUID>> shopScope() {
        return current().filter(access -> !access.owner() && !access.allShops()).map(WorkspaceAccess::shopIds);
    }

    @Override
    public <T> List<T> visible(List<T> items, Function<T, UUID> shopOf) {
        Optional<Set<UUID>> scope = shopScope();
        if (scope.isEmpty()) {
            return items;
        }
        return items.stream().filter(item -> {
            UUID shop = shopOf.apply(item);
            return shop == null || scope.get().contains(shop);
        }).toList();
    }
}
