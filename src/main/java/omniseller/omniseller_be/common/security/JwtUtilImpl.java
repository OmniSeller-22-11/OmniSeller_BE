package omniseller.omniseller_be.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtUtilImpl implements JwtUtil {

    private final SecretKey secretKey;
    private final long accessTtlMinutes;

    public JwtUtilImpl(@Value("${app.jwt.secret}") String secret,
                       @Value("${app.jwt.access-ttl-minutes}") long accessTtlMinutes) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlMinutes = accessTtlMinutes;
    }

    @Override
    public String generateAccessToken(UUID userId, UUID workspaceId, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
            .subject(userId.toString())
            .claim("workspaceId", workspaceId.toString())
            .claim("role", role)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(accessTtlMinutes, ChronoUnit.MINUTES)))
            .signWith(secretKey)
            .compact();
    }

    @Override
    public String generateRefreshToken() {
        return UUID.randomUUID().toString();
    }

    @Override
    public JwtClaims parseAccessToken(String token) {
        Claims claims = Jwts.parser()
            .verifyWith(secretKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        UUID workspaceId = UUID.fromString(claims.get("workspaceId", String.class));
        String role = claims.get("role", String.class);
        return new JwtClaims(userId, workspaceId, role);
    }
}
