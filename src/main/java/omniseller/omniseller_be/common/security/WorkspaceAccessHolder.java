package omniseller.omniseller_be.common.security;

import java.util.Optional;

public final class WorkspaceAccessHolder {

    private static final ThreadLocal<WorkspaceAccess> CURRENT = new ThreadLocal<>();

    private WorkspaceAccessHolder() {
    }

    public static void set(WorkspaceAccess access) {
        CURRENT.set(access);
    }

    public static Optional<WorkspaceAccess> get() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static void clear() {
        CURRENT.remove();
    }
}
