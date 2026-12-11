package omniseller.omniseller_be.common.security;

import java.util.Optional;
import java.util.function.Supplier;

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

    public static <T> T asSystem(Supplier<T> work) {
        WorkspaceAccess previous = CURRENT.get();
        CURRENT.remove();
        try {
            return work.get();
        } finally {
            if (previous != null) {
                CURRENT.set(previous);
            }
        }
    }
}
