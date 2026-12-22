package sonus.project.controller;

import sonus.project.dto.common.PageResponse;
import sonus.project.dto.concert.ConcertPinnedInfoRequest;
import sonus.project.dto.concert.ConcertRequest;
import sonus.project.dto.concert.ConcertResponse;
import sonus.project.dto.concert.ConcertSummaryResponse;
import sonus.project.dto.employment.AssignEmploymentRequest;
import sonus.project.dto.employment.EmploymentResponse;
import sonus.project.dto.user.UserResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.repository.UserRepository;
import sonus.project.security.CurrentUserService;
import sonus.project.security.JwtService;
import sonus.project.security.RestAccessDeniedHandler;
import sonus.project.security.RestAuthenticationEntryPoint;
import sonus.project.security.SecurityConfig;
import sonus.project.security.SecurityProblemWriter;
import sonus.project.service.ConcertService;
import sonus.project.service.DashboardService;
import sonus.project.service.EmploymentService;
import sonus.project.service.GuideService;
import sonus.project.service.UserService;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({
        ConcertController.class,
        EmploymentController.class,
        ManagerConcertController.class,
        AdminUserController.class,
        AdminConcertController.class
})
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ManagementControllersTest {

    private static final String AUTHORIZATION = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ConcertService concertService;

    @MockitoBean
    private EmploymentService employmentService;

    @MockitoBean
    private DashboardService dashboardService;

    @MockitoBean
    private GuideService guideService;

    @MockitoBean
    private UserService userService;

    @Test
    void concertEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/concerts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void employeeListsConcertsWithPaging() throws Exception {
        UUID userId = authenticate();
        when(concertService.listVisible(userId, 1, 10))
                .thenReturn(concertPage(1, 10));

        mockMvc.perform(get("/api/v1/concerts")
                        .param("page", "1")
                        .param("size", "10")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Title"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.hasNext").value(true));

        verify(concertService).listVisible(userId, 1, 10);
    }

    @Test
    void adminListsAllConcertsWithPaging() throws Exception {
        UUID userId = authenticate();
        when(concertService.listAll(userId, 0, 50))
                .thenReturn(concertPage(0, 50));

        mockMvc.perform(get("/api/v1/admin/concerts")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Title"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50));

        verify(concertService).listAll(userId, 0, 50);
    }

    @Test
    void managerCreatesConcertOnBehalfOfCurrentUser() throws Exception {
        UUID userId = authenticate();
        ConcertResponse response = concertResponse();
        when(concertService.create(eq(userId), any(ConcertRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/manager/concerts")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Title",
                                  "description": "Description",
                                  "city": "City",
                                  "venue": "Venue",
                                  "startsAt": "2026-11-03T18:00:00Z"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Title"));

        verify(concertService).create(eq(userId), any(ConcertRequest.class));
    }

    @Test
    void managerUpdatesPinnedInfoOnBehalfOfCurrentUser() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(concertService.updatePinnedInfo(
                eq(userId),
                eq(concertId),
                any(ConcertPinnedInfoRequest.class)
        )).thenReturn(concertResponse());

        mockMvc.perform(put("/api/v1/manager/concerts/{concertId}/pinned-info", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pinnedText": "Pinned",
                                  "contacts": "contacts@example.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinnedText").value("Pinned"))
                .andExpect(jsonPath("$.contacts").value("contacts@example.com"));

        verify(concertService).updatePinnedInfo(
                eq(userId),
                eq(concertId),
                any(ConcertPinnedInfoRequest.class)
        );
    }

    @Test
    void managerAssignsStaffOnBehalfOfCurrentUser() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        EmploymentResponse response = employmentResponse(concertId, targetUserId);
        when(employmentService.assign(
                eq(userId),
                eq(concertId),
                any(AssignEmploymentRequest.class)
        )).thenReturn(response);

        mockMvc.perform(post("/api/v1/manager/concerts/{concertId}/staff", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": "%s",
                                  "role": "SCAN"
                                }
                                """.formatted(targetUserId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("SCAN"));

        verify(employmentService).assign(
                eq(userId),
                eq(concertId),
                any(AssignEmploymentRequest.class)
        );
    }

    @Test
    void managerRemovesStaffAssignment() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();

        mockMvc.perform(delete(
                                "/api/v1/manager/concerts/{concertId}/staff/{employmentId}",
                                concertId,
                                employmentId
                        )
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(employmentService).remove(userId, concertId, employmentId);
    }

    @Test
    void adminListsUsers() throws Exception {
        UUID userId = authenticate();
        when(userService.listUsers(userId)).thenReturn(List.of(userResponse()));

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("test@example.com"));

        verify(userService).listUsers(userId);
    }

    @Test
    void adminChangesManagerFlag() throws Exception {
        UUID userId = authenticate();
        UUID targetUserId = UUID.randomUUID();
        when(userService.setManager(userId, targetUserId, true)).thenReturn(userResponse());

        mockMvc.perform(put("/api/v1/admin/users/{userId}/manager", targetUserId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"value": true}
                                """))
                .andExpect(status().isOk());

        verify(userService).setManager(userId, targetUserId, true);
    }

    @Test
    void adminDeletesConcert() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/admin/concerts/{concertId}", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(concertService).delete(userId, concertId);
    }

    @Test
    void nonAdminCannotAccessAdminEndpoints() throws Exception {
        authenticate(false);

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verify(userService, never()).listUsers(any());
    }

    private UUID authenticate() {
        return authenticate(true);
    }

    private UUID authenticate(boolean admin) {
        UUID userId = UUID.randomUUID();
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("test@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        user.setAdmin(admin);

        when(jwtService.parseAccessToken("test-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return userId;
    }

    private PageResponse<ConcertResponse> concertPage(int page, int size) {
        return new PageResponse<>(
                List.of(concertResponse()),
                page,
                size,
                size + 1L,
                2,
                true,
                page > 0
        );
    }

    private ConcertResponse concertResponse() {
        UserSummaryResponse creator = new UserSummaryResponse(
                UUID.randomUUID(),
                "test@example.com",
                "Ivan",
                "Petrov",
                null
        );
        return new ConcertResponse(
                UUID.randomUUID(),
                "Title",
                "Description",
                "Pinned",
                "contacts@example.com",
                "City",
                "Venue",
                Instant.parse("2026-11-03T18:00:00Z"),
                ConcertStatus.DRAFT,
                creator,
                Instant.now(),
                Instant.now()
        );
    }

    private EmploymentResponse employmentResponse(UUID concertId, UUID targetUserId) {
        UserSummaryResponse target = new UserSummaryResponse(
                targetUserId,
                "target@example.com",
                "Target",
                "User",
                null
        );
        return new EmploymentResponse(
                UUID.randomUUID(),
                new ConcertSummaryResponse(
                        concertId,
                        "Title",
                        "City",
                        "Venue",
                        Instant.parse("2026-11-03T18:00:00Z"),
                        ConcertStatus.DRAFT,
                        "Pinned",
                        "contacts@example.com"
                ),
                target,
                ConcertRole.SCAN,
                EmploymentStatus.ACTIVE,
                Instant.now()
        );
    }

    private UserResponse userResponse() {
        return new UserResponse(
                UUID.randomUUID(),
                "test@example.com",
                "Ivan",
                "Petrov",
                null,
                null,
                false,
                true,
                false,
                Instant.now(),
                Instant.now()
        );
    }
}
