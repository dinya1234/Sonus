package sonus.project.security;

import sonus.project.exception.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-must-be-at-least-32-bytes-long";

    private JwtService service;

    @BeforeEach
    void setUp() {
        service = new JwtService(new JwtProperties(
                SECRET,
                Duration.ofMinutes(30),
                Duration.ofDays(7)
        ));
    }

    @Test
    void accessTokenRoundTrip() {
        UUID userId = UUID.randomUUID();

        JwtService.IssuedToken token = service.createAccessToken(userId);

        assertThat(service.parseAccessToken(token.value())).isEqualTo(userId);
        assertThat(service.accessTokenTtlSeconds()).isEqualTo(1800);
    }

    @Test
    void refreshTokenRoundTrip() {
        UUID userId = UUID.randomUUID();

        JwtService.IssuedToken token = service.createRefreshToken(userId);

        assertThat(service.parseRefreshToken(token.value())).isEqualTo(userId);
    }

    @Test
    void tokensIssuedForSameUserAreUnique() {
        UUID userId = UUID.randomUUID();

        JwtService.IssuedToken first = service.createRefreshToken(userId);
        JwtService.IssuedToken second = service.createRefreshToken(userId);

        assertThat(first.value()).isNotEqualTo(second.value());
    }

    @Test
    void refreshTokenCannotBeUsedAsAccessToken() {
        JwtService.IssuedToken refreshToken = service.createRefreshToken(UUID.randomUUID());

        assertThatThrownBy(() -> service.parseAccessToken(refreshToken.value()))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN"));
    }

    @Test
    void malformedTokenIsRejected() {
        assertThatThrownBy(() -> service.parseAccessToken("not-a-jwt"))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN"));
    }

    @Test
    void shortSecretIsRejected() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties(
                "short",
                Duration.ofMinutes(30),
                Duration.ofDays(7)
        ))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void placeholderSecretsAreRejected() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties(
                "change-me-to-a-random-32-byte-secret",
                Duration.ofMinutes(30),
                Duration.ofDays(7)
        ))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService(new JwtProperties(
                "dev-only-secret-change-me-in-production-0123456789",
                Duration.ofMinutes(30),
                Duration.ofDays(7)
        ))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService(new JwtProperties(
                "a".repeat(40),
                Duration.ofMinutes(30),
                Duration.ofDays(7)
        ))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void nonPositiveTtlIsRejected() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties(
                SECRET,
                Duration.ZERO,
                Duration.ofDays(7)
        ))).isInstanceOf(IllegalStateException.class);
    }
}
