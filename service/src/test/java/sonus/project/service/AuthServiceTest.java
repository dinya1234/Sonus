package sonus.project.service;

import sonus.project.dto.auth.AuthResponse;
import sonus.project.dto.auth.LoginRequest;
import sonus.project.dto.auth.RefreshTokenRequest;
import sonus.project.dto.auth.RegisterRequest;
import sonus.project.entity.RefreshToken;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.UnauthorizedException;
import sonus.project.repository.UserRepository;
import sonus.project.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, passwordEncoder, jwtService, refreshTokenService);
    }

    @Test
    void registerCreatesUserAndReturnsTokens() {
        UUID userId = UUID.randomUUID();
        when(userRepository.existsByEmailIgnoreCase("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", userId);
            return user;
        });

        stubIssuedTokens(userId);

        AuthResponse response = service.register(new RegisterRequest(
                " Test@Example.com ",
                "password123",
                " Ivan ",
                " Petrov ",
                "  "
        ));

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(1800);
        assertThat(response.user().email()).isEqualTo("test@example.com");
        assertThat(response.user().firstName()).isEqualTo("Ivan");
        assertThat(response.user().isManager()).isFalse();
        assertThat(response.user().isAdmin()).isFalse();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("test@example.com");
        assertThat(saved.getPasswordHash()).isEqualTo("hash");
        assertThat(saved.getPhone()).isNull();
        verify(refreshTokenService).store(eq(saved), eq("refresh-token"), any(Instant.class));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("test@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(registerRequest()))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("EMAIL_ALREADY_EXISTS"));

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerRejectsShortPassword() {
        assertThatThrownBy(() -> service.register(new RegisterRequest(
                "test@example.com",
                "short",
                "Ivan",
                "Petrov",
                null
        ))).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void registerRejectsInvalidEmail() {
        assertThatThrownBy(() -> service.register(new RegisterRequest(
                "not-an-email",
                "password123",
                "Ivan",
                "Petrov",
                null
        ))).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void loginReturnsTokens() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        user.setPasswordHash("hash");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hash")).thenReturn(true);
        stubIssuedTokens(userId);

        AuthResponse response = service.login(new LoginRequest("test@example.com", "password123"));

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.user().id()).isEqualTo(userId);
        verify(refreshTokenService).store(eq(user), eq("refresh-token"), any(Instant.class));
    }

    @Test
    void loginRejectsInvalidPassword() {
        User user = user(UUID.randomUUID(), false);
        user.setPasswordHash("hash");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("test@example.com", "wrong-password")))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_CREDENTIALS"));
    }

    @Test
    void loginPerformsPasswordCheckForUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("unknown@example.com", "password123")))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_CREDENTIALS"));

        verify(passwordEncoder).matches(eq("password123"), anyString());
    }

    @Test
    void loginRejectsBlockedUser() {
        User user = user(UUID.randomUUID(), true);
        user.setPasswordHash("hash");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hash")).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginRequest("test@example.com", "password123")))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("USER_BLOCKED"));
    }

    @Test
    void refreshRotatesTokensAndRevokesUsedToken() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        RefreshToken stored = storedToken(user, Instant.now().plusSeconds(3600), null);
        when(jwtService.parseRefreshToken("refresh-token-value")).thenReturn(userId);
        when(refreshTokenService.findByRawToken("refresh-token-value"))
                .thenReturn(Optional.of(stored));
        when(refreshTokenService.consume(stored)).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        stubIssuedTokens(userId);

        AuthResponse response = service.refresh(new RefreshTokenRequest("refresh-token-value"));

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        verify(refreshTokenService).consume(stored);
        verify(refreshTokenService).store(eq(user), eq("refresh-token"), any(Instant.class));
    }

    @Test
    void refreshRejectsUnknownUser() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        when(jwtService.parseRefreshToken("refresh-token-value")).thenReturn(userId);
        when(refreshTokenService.findByRawToken("refresh-token-value"))
                .thenReturn(Optional.of(storedToken(user, Instant.now().plusSeconds(3600), null)));
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh(new RefreshTokenRequest("refresh-token-value")))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN"));
    }

    @Test
    void refreshRejectsUnknownToken() {
        UUID userId = UUID.randomUUID();
        when(jwtService.parseRefreshToken("refresh-token-value")).thenReturn(userId);
        when(refreshTokenService.findByRawToken("refresh-token-value")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh(new RefreshTokenRequest("refresh-token-value")))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN"));
    }

    @Test
    void refreshRejectsRevokedTokenWithoutRevokingOtherSessions() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        RefreshToken stored = storedToken(user, Instant.now().plusSeconds(3600), Instant.now());
        when(jwtService.parseRefreshToken("refresh-token-value")).thenReturn(userId);
        when(refreshTokenService.findByRawToken("refresh-token-value"))
                .thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.refresh(new RefreshTokenRequest("refresh-token-value")))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN"));

        verify(refreshTokenService, never()).revokeAllForUser(any());
        verify(refreshTokenService, never()).consume(any());
    }

    @Test
    void refreshRejectsExpiredToken() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        RefreshToken stored = storedToken(user, Instant.now().minusSeconds(1), null);
        when(jwtService.parseRefreshToken("refresh-token-value")).thenReturn(userId);
        when(refreshTokenService.findByRawToken("refresh-token-value"))
                .thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.refresh(new RefreshTokenRequest("refresh-token-value")))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN"));

        verify(refreshTokenService, never()).consume(any());
    }

    @Test
    void refreshRejectsConcurrentlyConsumedTokenWithoutRevokingOtherSessions() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        RefreshToken stored = storedToken(user, Instant.now().plusSeconds(3600), null);
        when(jwtService.parseRefreshToken("refresh-token-value")).thenReturn(userId);
        when(refreshTokenService.findByRawToken("refresh-token-value"))
                .thenReturn(Optional.of(stored));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(refreshTokenService.consume(stored)).thenReturn(false);

        assertThatThrownBy(() -> service.refresh(new RefreshTokenRequest("refresh-token-value")))
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN"));

        verify(refreshTokenService).consume(stored);
        verify(refreshTokenService, never()).revokeAllForUser(any());
    }

    @Test
    void refreshRejectsBlockedUserWithoutRevokingOtherSessions() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, true);
        RefreshToken stored = storedToken(user, Instant.now().plusSeconds(3600), null);
        when(jwtService.parseRefreshToken("refresh-token-value")).thenReturn(userId);
        when(refreshTokenService.findByRawToken("refresh-token-value"))
                .thenReturn(Optional.of(stored));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.refresh(new RefreshTokenRequest("refresh-token-value")))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("USER_BLOCKED"));

        verify(refreshTokenService, never()).revokeAllForUser(any());
        verify(refreshTokenService, never()).consume(any());
    }

    @Test
    void logoutRevokesRefreshToken() {
        service.logout(new RefreshTokenRequest("refresh-token-value"));

        verify(refreshTokenService).revoke("refresh-token-value");
    }

    private RefreshToken storedToken(User user, Instant expiresAt, Instant revokedAt) {
        RefreshToken token = new RefreshToken();
        ReflectionTestUtils.setField(token, "id", UUID.randomUUID());
        token.setUser(user);
        token.setTokenHash(RefreshTokenService.hash("refresh-token-value"));
        token.setExpiresAt(expiresAt);
        token.setRevokedAt(revokedAt);
        return token;
    }

    private void stubIssuedTokens(UUID userId) {
        when(jwtService.createAccessToken(userId)).thenReturn(new JwtService.IssuedToken(
                "access-token",
                Instant.now().plusSeconds(1800)
        ));
        when(jwtService.createRefreshToken(userId)).thenReturn(new JwtService.IssuedToken(
                "refresh-token",
                Instant.now().plusSeconds(604800)
        ));
        when(jwtService.accessTokenTtlSeconds()).thenReturn(1800L);
    }

    private RegisterRequest registerRequest() {
        return new RegisterRequest(
                "test@example.com",
                "password123",
                "Ivan",
                "Petrov",
                null
        );
    }

    private User user(UUID id, boolean blocked) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail("test@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        user.setBlocked(blocked);
        return user;
    }
}
