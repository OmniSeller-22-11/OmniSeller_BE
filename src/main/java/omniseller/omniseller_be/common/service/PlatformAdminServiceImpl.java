package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.auth.repository.UserAccountRepository;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PlatformAdminServiceImpl implements PlatformAdminService {

    private static final String NOT_ADMIN_MESSAGE = "Chỉ admin 22.11 Creative được chỉnh sửa trang";

    private final UserAccountRepository userAccountRepository;
    private final Set<String> adminEmails;

    public PlatformAdminServiceImpl(UserAccountRepository userAccountRepository,
                                    @Value("${app.site.admin-emails:}") String adminEmails) {
        this.userAccountRepository = userAccountRepository;
        this.adminEmails = Arrays.stream(adminEmails.split(","))
            .map(PlatformAdminServiceImpl::normalize)
            .filter(email -> !email.isEmpty())
            .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean isPlatformAdmin(String email) {
        return email != null && adminEmails.contains(normalize(email));
    }

    @Override
    @Transactional(readOnly = true)
    public void requirePlatformAdmin(UUID userId) {
        boolean allowed = userId != null && userAccountRepository.findById(userId)
            .map(user -> isPlatformAdmin(user.getEmail()))
            .orElse(false);
        if (!allowed) {
            throw new ForbiddenException(NOT_ADMIN_MESSAGE);
        }
    }

    @Override
    public List<String> adminEmails() {
        return adminEmails.stream().sorted().toList();
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
