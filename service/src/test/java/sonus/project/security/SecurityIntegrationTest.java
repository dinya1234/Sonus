package sonus.project.security;

import sonus.project.controller.AuthController;
import sonus.project.controller.UserController;
import sonus.project.dto.auth.AuthResponse;
import sonus.project.dto.auth.LoginRequest;
import sonus.project.dto.auth.RefreshTokenRequest;
import sonus.project.dto.common.PageResponse;
import sonus.project.dto.user.UserResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.exception.UnauthorizedException;
import sonus.project.repository.UserRepository;
import sonus.project.service.AuthService;
import sonus.project.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({UserController.class, AuthController.class})
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AuthService authService;

    @Test
    void loginEndpointIsPublic() throws Exception {
        UUID userId = UUID.randomUUID();
        UserResponse userResponse = new UserResponse(
                userId,
                "test@example.com",
                "Ivan",
                "Petrov",
                null,
                null,
                false,
                false,
                false,
                Instant.now(),
                Instant.now()
        );
        when(authService.login(any(LoginRequest.class))).thenReturn(new AuthResponse(
                "access-token",
                "refresh-token",
                "Bearer",
                1800,
                userResponse
        ));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "test@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.user.email").value("test@example.com"));
    }

    @Test
    void registrationEndpointIsNoLongerPublic() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "new@example.com",
                                  "password": "password123",
                                  "firstName": "New",
                                  "lastName": "User"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndpointIsPublicAndIdempotent() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "refresh-token-value"
                                }
                                """))
                .andExpect(status().isNoContent());

        verify(authService).logout(any(RefreshTokenRequest.class));
    }

    @Test
    void requestWithoutTokenReturnsUnauthorizedProblem() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void anyAuthenticatedEmployeeCanSearchDirectory() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);

        when(jwtService.parseAccessToken("valid-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userService.searchDirectory(userId, "ivan", 0, 20)).thenReturn(new PageResponse<>(
                List.of(new UserSummaryResponse(
                        UUID.randomUUID(),
                        "ivan@example.com",
                        "Ivan",
                        "Petrov",
                        null
                )),
                0,
                20,
                1,
                1,
                false,
                false
        ));

        mockMvc.perform(get("/api/v1/users")
                        .param("query", "ivan")
                        .param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value("ivan@example.com"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(userService).searchDirectory(userId, "ivan", 0, 20);
    }

    @Test
    void requestWithValidTokenReturnsProfile() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        UserResponse response = new UserResponse(
                userId,
                "test@example.com",
                "Ivan",
                "Petrov",
                null,
                null,
                false,
                false,
                false,
                Instant.now(),
                Instant.now()
        );

        when(jwtService.parseAccessToken("valid-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userService.getProfile(userId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    void requestWithInvalidTokenReturnsUnauthorizedProblem() throws Exception {
        when(jwtService.parseAccessToken("invalid-token"))
                .thenThrow(new UnauthorizedException("INVALID_TOKEN", "Токен недействителен"));

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void requestWithBlockedUserReturnsForbiddenProblem() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = user(userId, true);

        when(jwtService.parseAccessToken("blocked-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer blocked-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_BLOCKED"));
    }

    @Test
    void authenticatedEmployeeUploadsAvatar() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = user(userId, false);
        UserResponse response = new UserResponse(
                userId,
                "test@example.com",
                "Ivan",
                "Petrov",
                null,
                "/api/v1/users/" + userId + "/avatar",
                false,
                false,
                false,
                Instant.now(),
                Instant.now()
        );
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[]{1, 2, 3}
        );

        when(jwtService.parseAccessToken("valid-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userService.uploadAvatar(eq(userId), any())).thenReturn(response);

        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl")
                        .value("/api/v1/users/" + userId + "/avatar"));

        verify(userService).uploadAvatar(eq(userId), any());
    }

    @Test
    void authenticatedEmployeeDeletesAvatarWithNoContent() throws Exception {
        UUID userId = UUID.randomUUID();
        when(jwtService.parseAccessToken("valid-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId, false)));

        mockMvc.perform(delete("/api/v1/users/me/avatar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(userService).deleteAvatar(userId);
    }

    @Test
    void authenticatedEmployeeDownloadsAvatar() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User user = user(userId, false);
        byte[] content = "avatar".getBytes(StandardCharsets.UTF_8);
        when(jwtService.parseAccessToken("valid-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userService.loadAvatar(userId, targetId))
                .thenReturn(new ByteArrayResource(content) {
                    @Override
                    public String getFilename() {
                        return "avatar.png";
                    }
                });

        mockMvc.perform(get("/api/v1/users/{userId}/avatar", targetId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(content));

        verify(userService).loadAvatar(userId, targetId);
    }

    @Test
    void avatarUploadRequiresAuthentication() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[]{1}
        );

        mockMvc.perform(multipart("/api/v1/users/me/avatar").file(file))
                .andExpect(status().isUnauthorized());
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
