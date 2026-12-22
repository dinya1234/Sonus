package sonus.project.service;

import sonus.project.dto.push.DeviceTokenResponse;
import sonus.project.dto.push.RegisterDeviceTokenRequest;
import sonus.project.entity.DevicePlatform;
import sonus.project.entity.DeviceToken;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.DeviceTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceTokenServiceTest {

    @Mock
    private DeviceTokenRepository deviceTokenRepository;

    @Mock
    private ConcertAccessService accessService;

    private DeviceTokenService service;

    @BeforeEach
    void setUp() {
        service = new DeviceTokenService(deviceTokenRepository, accessService);
    }

    @Test
    void registerCreatesTokenWithoutReturningIt() {
        UUID actorId = UUID.randomUUID();
        User actor = user(actorId);
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(deviceTokenRepository.findByToken("fcm-token")).thenReturn(Optional.empty());

        DeviceTokenResponse response = service.register(actorId, new RegisterDeviceTokenRequest(
                "  fcm-token  ",
                DevicePlatform.ANDROID,
                "device-1",
                "1.0"
        ));

        ArgumentCaptor<DeviceToken> captor = ArgumentCaptor.forClass(DeviceToken.class);
        verify(deviceTokenRepository).save(captor.capture());
        DeviceToken saved = captor.getValue();
        assertThat(saved.getUser()).isSameAs(actor);
        assertThat(saved.getToken()).isEqualTo("fcm-token");
        assertThat(saved.getPlatform()).isEqualTo(DevicePlatform.ANDROID);
        assertThat(saved.getDeviceId()).isEqualTo("device-1");
        assertThat(saved.getAppVersion()).isEqualTo("1.0");
        assertThat(saved.getLastUsedAt()).isNotNull();
        assertThat(response.platform()).isEqualTo(DevicePlatform.ANDROID);
        assertThat(response.toString()).doesNotContain("fcm-token");
    }

    @Test
    void registerReassignsExistingTokenToCurrentUser() {
        UUID actorId = UUID.randomUUID();
        User actor = user(actorId);
        DeviceToken existing = new DeviceToken();
        existing.setUser(user(UUID.randomUUID()));
        existing.setToken("fcm-token");
        existing.setPlatform(DevicePlatform.IOS);
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(deviceTokenRepository.findByToken("fcm-token")).thenReturn(Optional.of(existing));

        service.register(actorId, new RegisterDeviceTokenRequest(
                "fcm-token", DevicePlatform.ANDROID, null, null
        ));

        verify(deviceTokenRepository).save(existing);
        assertThat(existing.getUser()).isSameAs(actor);
        assertThat(existing.getPlatform()).isEqualTo(DevicePlatform.ANDROID);
        assertThat(existing.getDeviceId()).isNull();
    }

    @Test
    void registerRejectsBlankToken() {
        UUID actorId = UUID.randomUUID();
        when(accessService.requireActiveUser(actorId)).thenReturn(user(actorId));

        assertThatThrownBy(() -> service.register(actorId, new RegisterDeviceTokenRequest(
                "  ", DevicePlatform.ANDROID, null, null
        )))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Token");
        verify(deviceTokenRepository, never()).save(any());
    }

    @Test
    void registerRejectsMissingPlatform() {
        UUID actorId = UUID.randomUUID();
        when(accessService.requireActiveUser(actorId)).thenReturn(user(actorId));

        assertThatThrownBy(() -> service.register(actorId, new RegisterDeviceTokenRequest(
                "fcm-token", null, null, null
        )))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Platform");
        verify(deviceTokenRepository, never()).save(any());
    }

    @Test
    void listReturnsOnlyCurrentUserTokens() {
        UUID actorId = UUID.randomUUID();
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        DeviceToken first = token(firstId, actorId, "first");
        DeviceToken second = token(secondId, actorId, "second");
        when(accessService.requireActiveUser(actorId)).thenReturn(user(actorId));
        when(deviceTokenRepository.findByUserId(actorId)).thenReturn(List.of(second, first));

        List<DeviceTokenResponse> result = service.list(actorId);

        assertThat(result).extracting(DeviceTokenResponse::id)
                .containsExactlyInAnyOrder(firstId, secondId);
        assertThat(result).allSatisfy(response -> assertThat(response.toString()).doesNotContain("first"));
    }

    @Test
    void deleteRemovesOnlyOwnToken() {
        UUID actorId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        DeviceToken token = token(tokenId, actorId, "fcm-token");
        when(accessService.requireActiveUser(actorId)).thenReturn(user(actorId));
        when(deviceTokenRepository.findByIdAndUserId(tokenId, actorId)).thenReturn(Optional.of(token));

        service.delete(actorId, tokenId);

        verify(deviceTokenRepository).delete(token);
    }

    @Test
    void deleteForeignTokenIsNotFound() {
        UUID actorId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        when(accessService.requireActiveUser(actorId)).thenReturn(user(actorId));
        when(deviceTokenRepository.findByIdAndUserId(tokenId, actorId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(actorId, tokenId))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("DEVICE_TOKEN_NOT_FOUND"));
        verify(deviceTokenRepository, never()).delete(any());
    }

    private User user(UUID id) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail("user@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        return user;
    }

    private DeviceToken token(UUID id, UUID userId, String tokenValue) {
        DeviceToken token = new DeviceToken();
        ReflectionTestUtils.setField(token, "id", id);
        ReflectionTestUtils.setField(token, "createdAt", java.time.Instant.now());
        token.setUser(user(userId));
        token.setToken(tokenValue);
        token.setPlatform(DevicePlatform.ANDROID);
        return token;
    }
}
