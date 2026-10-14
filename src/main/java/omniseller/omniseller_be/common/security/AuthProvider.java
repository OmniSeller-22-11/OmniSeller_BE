package omniseller.omniseller_be.common.security;

import java.util.Map;

public interface AuthProvider {

    String getProviderName();

    AuthResult authenticate(Map<String, String> params);

    boolean supports(String providerName);
}
