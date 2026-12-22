package sonus.project.service;

import sonus.project.entity.RefreshToken;
import sonus.project.entity.User;
import sonus.project.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(refreshTokenRepository);
    }

    @Test
    void hashIsStableAndDoesNotExposeRawToken() {
        String first = RefreshTokenService.hash("token-value");
        String second = RefreshTokenService.hash("token-value");

        assertThat(first).isEqualTo(second);
        assertThat(first).hasSize(64);
        assertThat(first).doesNotContain("token-value");
        assertThat(RefreshTokenService.hash("another-token")).isNotEqualTo(first);
    }

    @Test
    void storePersistsOnlyTokenHash() {
        User user = user();
        Instant expiresAt = Instant.now().plusSeconds(3600);

        service.store(user, "raw-token", expiresAt);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();
        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getTokenHash()).isEqualTo(RefreshTokenService.hash("raw-token"));
        assertThat(saved.getTokenHash()).doesNotContain("raw-token");
        assertThat(saved.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(saved.getRevokedAt()).isNull();
    }

    @Test
    void findByRawTokenUsesHash() {
        RefreshToken token = new RefreshToken();
        when(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash("raw-token")))
                .thenReturn(Optional.of(token));

        assertThat(service.findByRawToken("raw-token")).containsSame(token);
    }

    @Test
    void consumeReturnsTrueWhenTokenWasActive() {
        RefreshToken token = token(UUID.randomUUID());
        when(refreshTokenRepository.revokeIfActive(eq(token.getId()), any(Instant.class)))
                .thenReturn(1);

        assertThat(service.consume(token)).isTrue();
    }

    @Test
    void consumeReturnsFalseWhenTokenWasAlreadyRevoked() {
        RefreshToken token = token(UUID.randomUUID());
        when(refreshTokenRepository.revokeIfActive(eq(token.getId()), any(Instant.class)))
                .thenReturn(0);

        assertThat(service.consume(token)).isFalse();
    }

    @Test
    void revokeRevokesKnownToken() {
        RefreshToken token = token(UUID.randomUUID());
        when(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash("raw-token")))
                .thenReturn(Optional.of(token));

        service.revoke("raw-token");

        verify(refreshTokenRepository).revokeIfActive(eq(token.getId()), any(Instant.class));
    }

    @Test
    void revokeIgnoresUnknownToken() {
        when(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash("raw-token")))
                .thenReturn(Optional.empty());

        service.revoke("raw-token");

        verify(refreshTokenRepository, never()).revokeIfActive(any(), any());
    }

    @Test
    void revokeAllForUserRevokesOnlyActiveTokens() {
        UUID userId = UUID.randomUUID();

        service.revokeAllForUser(userId);

        verify(refreshTokenRepository).revokeAllActiveForUser(eq(userId), any(Instant.class));
    }

    private User user() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail("test@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        return user;
    }

    private RefreshToken token(UUID id) {
        RefreshToken token = new RefreshToken();
        ReflectionTestUtils.setField(token, "id", id);
        token.setUser(user());
        token.setTokenHash("hash");
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        return token;
    }
}
