package omniseller.omniseller_be.common.security;

import omniseller.omniseller_be.auth.entity.UserAccount;
import omniseller.omniseller_be.auth.repository.UserAccountRepository;
import omniseller.omniseller_be.common.exception.UnauthorizedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class CredentialsAuthProvider implements AuthProvider {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public CredentialsAuthProvider(UserAccountRepository userAccountRepository,
                                   PasswordEncoder passwordEncoder) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public String getProviderName() {
        return "credentials";
    }

    @Override
    public AuthResult authenticate(Map<String, String> params) {
        String email = params.get("email");
        String password = params.get("password");

        UserAccount user = userAccountRepository.findByEmail(email)
            .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (user.getPasswordHash() == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        return new AuthResult(user.getId(), user.getEmail(), user.getName(), false);
    }

    @Override
    public boolean supports(String providerName) {
        return "credentials".equals(providerName);
    }
}
