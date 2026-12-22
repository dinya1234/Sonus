package sonus.project.controller;

import sonus.project.dto.push.DeviceTokenResponse;
import sonus.project.entity.DevicePlatform;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.repository.UserRepository;
import sonus.project.security.CurrentUserService;
import sonus.project.security.JwtService;
import sonus.project.security.RestAccessDeniedHandler;
import sonus.project.security.RestAuthenticationEntryPoint;
import sonus.project.security.SecurityConfig;
import sonus.project.security.SecurityProblemWriter;
import sonus.project.service.DeviceTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeviceTokenController.class)
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class DeviceTokenControllerTest {

    private static final String AUTHORIZATION = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private DeviceTokenService deviceTokenService;

    @Test
    void deviceTokenEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me/device-tokens"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void userRegistersDeviceTokenForCurrentUser() throws Exception {
        UUID userId = authenticate();
        UUID tokenId = UUID.randomUUID();
        when(deviceTokenService.register(eq(userId), any())).thenReturn(response(tokenId));

        mockMvc.perform(post("/api/v1/users/me/device-tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"fcm-token\",\"platform\":\"ANDROID\"}")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(tokenId.toString()))
                .andExpect(jsonPath("$.platform").value("ANDROID"))
                .andExpect(jsonPath("$.token").doesNotExist());

        verify(deviceTokenService).register(eq(userId), any());
    }

    @Test
    void userListsOwnDeviceTokens() throws Exception {
        UUID userId = authenticate();
        UUID tokenId = UUID.randomUUID();
        when(deviceTokenService.list(userId)).thenReturn(List.of(response(tokenId)));

        mockMvc.perform(get("/api/v1/users/me/device-tokens")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(tokenId.toString()));

        verify(deviceTokenService).list(userId);
    }

    @Test
    void userDeletesOwnDeviceToken() throws Exception {
        UUID userId = authenticate();
        UUID tokenId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/users/me/device-tokens/{tokenId}", tokenId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(deviceTokenService).delete(userId, tokenId);
    }

    @Test
    void tokenIsRequired() throws Exception {
        authenticate();

        mockMvc.perform(post("/api/v1/users/me/device-tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"platform\":\"ANDROID\"}")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private UUID authenticate() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("test@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");

        when(jwtService.parseAccessToken("test-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return userId;
    }

    private DeviceTokenResponse response(UUID tokenId) {
        return new DeviceTokenResponse(
                tokenId,
                DevicePlatform.ANDROID,
                "device-1",
                "1.0",
                Instant.now(),
                Instant.now()
        );
    }
}
