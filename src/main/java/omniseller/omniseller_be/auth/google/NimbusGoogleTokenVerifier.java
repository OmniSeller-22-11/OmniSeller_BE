package omniseller.omniseller_be.auth.google;

import omniseller.omniseller_be.common.exception.ServiceUnavailableException;
import omniseller.omniseller_be.common.exception.UnauthorizedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Set;

@Component
public class NimbusGoogleTokenVerifier implements GoogleTokenVerifier {

    private static final Set<String> GOOGLE_ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final String EMAIL_CLAIM = "email";
    private static final String EMAIL_VERIFIED_CLAIM = "email_verified";
    private static final String NAME_CLAIM = "name";

    private final JwtDecoder jwtDecoder;

    public NimbusGoogleTokenVerifier(@Value("${app.auth.google.client-id:}") String clientId,
                                     @Value("${app.auth.google.jwk-set-uri}") String jwkSetUri) {
        this.jwtDecoder = clientId == null || clientId.isBlank() ? null : buildDecoder(clientId, jwkSetUri);
    }

    @Override
    public GoogleIdentity verify(String idToken) {
        if (jwtDecoder == null) {
            throw new ServiceUnavailableException(DISABLED_MESSAGE);
        }
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(idToken);
        } catch (JwtException ex) {
            throw new UnauthorizedException(INVALID_TOKEN_MESSAGE);
        }
        String email = jwt.getClaimAsString(EMAIL_CLAIM);
        boolean emailVerified = Boolean.TRUE.equals(jwt.getClaimAsBoolean(EMAIL_VERIFIED_CLAIM));
        if (!emailVerified || email == null || email.isBlank() || jwt.getSubject() == null) {
            throw new UnauthorizedException(INVALID_TOKEN_MESSAGE);
        }
        return new GoogleIdentity(jwt.getSubject(), email, jwt.getClaimAsString(NAME_CLAIM));
    }

    private static JwtDecoder buildDecoder(String clientId, String jwkSetUri) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(),
            new JwtClaimValidator<Object>(JwtClaimNames.ISS,
                issuer -> issuer != null && GOOGLE_ISSUERS.contains(issuer.toString())),
            new JwtClaimValidator<Object>(JwtClaimNames.AUD,
                audience -> audience instanceof Collection<?> values && values.contains(clientId))
        );
        decoder.setJwtValidator(validator);
        return decoder;
    }
}
