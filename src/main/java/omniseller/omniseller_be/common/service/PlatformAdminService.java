package omniseller.omniseller_be.common.service;

import java.util.List;
import java.util.UUID;

public interface PlatformAdminService {

    boolean isPlatformAdmin(String email);

    void requirePlatformAdmin(UUID userId);

    List<String> adminEmails();
}
