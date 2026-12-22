package sonus.project.security;

import sonus.project.exception.UnauthorizedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

@Service
public class JwtService {

    private static final String TOKEN_TYPE_CLAIM = "type";
    private static final String ACCESS_TOKEN_TYPE = "access";
    private static final String REFRESH_TOKEN_TYPE = "refresh";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtService(JwtProperties properties) {
        String secret = properties.secret();
        if (secret == null) {
            throw new IllegalStateException("JWT secret is required");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("JWT secret must be at least 32 bytes for HS256");
        }
        if (isPlaceholder(secret)) {
            throw new IllegalStateException("JWT secret must not be a placeholder");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.accessTtl = requirePositive(properties.accessTtl(), "JWT access TTL");
        this.refreshTtl = requirePositive(properties.refreshTtl(), "JWT refresh TTL");
    }

    public IssuedToken createAccessToken(UUID userId) {
        return createToken(userId, ACCESS_TOKEN_TYPE, accessTtl);
    }

    public IssuedToken createRefreshToken(UUID userId) {
        return createToken(userId, REFRESH_TOKEN_TYPE, refreshTtl);
    }

    public UUID parseAccessToken(String token) {
        return parseToken(token, ACCESS_TOKEN_TYPE);
    }

    public UUID parseRefreshToken(String token) {
        return parseToken(token, REFRESH_TOKEN_TYPE);
    }

    public long accessTokenTtlSeconds() {
        return accessTtl.toSeconds();
    }

    private IssuedToken createToken(UUID userId, String type, Duration ttl) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(ttl);

        String token = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim(TOKEN_TYPE_CLAIM, type)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        return new IssuedToken(token, expiresAt);
    }

    private UUID parseToken(String token, String expectedType) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("INVALID_TOKEN", "Токен отсутствует");
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException exception) {
            throw new UnauthorizedException("INVALID_TOKEN", "Токен недействителен или истёк");
        }

        String type = claims.get(TOKEN_TYPE_CLAIM, String.class);
        if (!expectedType.equals(type)) {
            throw new UnauthorizedException("INVALID_TOKEN", "Неверный тип токена");
        }

        String subject = claims.getSubject();
        if (subject == null) {
            throw new UnauthorizedException("INVALID_TOKEN", "Токен недействителен");
        }

        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException exception) {
            throw new UnauthorizedException("INVALID_TOKEN", "Токен недействителен");
        }
    }

    private boolean isPlaceholder(String secret) {
        String normalized = secret.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("change-me") || normalized.startsWith("dev-only")) {
            return true;
        }
        char first = normalized.charAt(0);
        for (int i = 1; i < normalized.length(); i++) {
            if (normalized.charAt(i) != first) {
                return false;
            }
        }
        return true;
    }

    private Duration requirePositive(Duration duration, String name) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalStateException(name + " must be positive");
        }
        return duration;
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
