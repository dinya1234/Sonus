package sonus.project.controller;

import sonus.project.dto.dashboard.DashboardResponse;
import sonus.project.dto.guide.GuideResponse;
import sonus.project.dto.rider.RiderItemResponse;
import sonus.project.dto.rider.RiderResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.RiderStatus;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.repository.UserRepository;
import sonus.project.security.CurrentUserService;
import sonus.project.security.JwtService;
import sonus.project.security.RestAccessDeniedHandler;
import sonus.project.security.RestAuthenticationEntryPoint;
import sonus.project.security.SecurityConfig;
import sonus.project.security.SecurityProblemWriter;
import sonus.project.service.DashboardService;
import sonus.project.service.EmploymentService;
import sonus.project.service.GuideService;
import sonus.project.service.RiderService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({RiderController.class, EmploymentController.class})
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class RiderControllersTest {

    private static final String AUTHORIZATION = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private RiderService riderService;

    @MockitoBean
    private EmploymentService employmentService;

    @MockitoBean
    private DashboardService dashboardService;

    @MockitoBean
    private GuideService guideService;

    @Test
    void riderEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/concerts/{concertId}/rider", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void managerAddsRiderItem() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(riderService.addItem(eq(userId), eq(concertId), any()))
                .thenReturn(itemResponse(false));

        mockMvc.perform(post("/api/v1/concerts/{concertId}/rider/items", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Вода",
                                  "description": "без газа",
                                  "quantity": 24,
                                  "unit": "бутылка"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Вода"))
                .andExpect(jsonPath("$.quantity").value(24));

        verify(riderService).addItem(eq(userId), eq(concertId), any());
    }

    @Test
    void managerUpdatesAndDeletesRiderItem() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        when(riderService.updateItem(eq(userId), eq(concertId), eq(itemId), any()))
                .thenReturn(itemResponse(false));

        mockMvc.perform(put(
                                "/api/v1/concerts/{concertId}/rider/items/{itemId}",
                                concertId,
                                itemId
                        )
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Вода",
                                  "quantity": 24
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Вода"));

        mockMvc.perform(delete(
                                "/api/v1/concerts/{concertId}/rider/items/{itemId}",
                                concertId,
                                itemId
                        )
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(riderService).deleteItem(userId, concertId, itemId);
    }

    @Test
    void managerConfirmsRider() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(riderService.confirm(userId, concertId))
                .thenReturn(riderResponse(concertId, RiderStatus.CONFIRMED, List.of(itemResponse(true))));

        mockMvc.perform(post("/api/v1/concerts/{concertId}/rider/confirm", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.items[0].purchased").value(true));

        verify(riderService).confirm(userId, concertId);
    }

    @Test
    void managerCompletesRider() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(riderService.complete(userId, concertId))
                .thenReturn(riderResponse(concertId, RiderStatus.COMPLETED, List.of(itemResponse(true))));

        mockMvc.perform(post("/api/v1/concerts/{concertId}/rider/complete", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(riderService).complete(userId, concertId);
    }

    @Test
    void concertAdminMarksItemPurchased() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        when(riderService.setPurchased(eq(userId), eq(concertId), eq(itemId), any()))
                .thenReturn(itemResponse(true));

        mockMvc.perform(put(
                                "/api/v1/concerts/{concertId}/rider/items/{itemId}/purchase",
                                concertId,
                                itemId
                        )
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"purchased": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purchased").value(true));

        verify(riderService).setPurchased(eq(userId), eq(concertId), eq(itemId), any());
    }

    @Test
    void dashboardOmitsUnavailableSections() throws Exception {
        UUID userId = authenticate();
        UUID employmentId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(dashboardService.dashboard(userId, employmentId)).thenReturn(
                new DashboardResponse(
                        employmentId,
                        ConcertRole.SCAN,
                        EmploymentStatus.ACTIVE,
                        new sonus.project.dto.concert.ConcertSummaryResponse(
                                concertId,
                                "Концерт",
                                "Москва",
                                "Площадка",
                                Instant.now(),
                                sonus.project.entity.ConcertStatus.PUBLISHED,
                                "Закреплённое описание",
                                "manager@example.com"
                        ),
                        new DashboardResponse.Tickets(10, 4, 6),
                        new DashboardResponse.AccessList(5, 2, 3),
                        null,
                        null
                )
        );

        mockMvc.perform(get("/api/v1/me/employments/{id}/dashboard", employmentId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("SCAN"))
                .andExpect(jsonPath("$.tickets.total").value(10))
                .andExpect(jsonPath("$.accessList.checked").value(2))
                .andExpect(jsonPath("$.merch").doesNotExist())
                .andExpect(jsonPath("$.rider").doesNotExist());
    }

    @Test
    void guideIsReturnedForEmployment() throws Exception {
        UUID userId = authenticate();
        UUID employmentId = UUID.randomUUID();
        when(guideService.guideForEmployment(userId, employmentId)).thenReturn(
                new GuideResponse(
                        UUID.randomUUID(),
                        ConcertRole.SCAN,
                        "Сканирование",
                        "Инструкция",
                        Instant.now(),
                        Instant.now()
                )
        );

        mockMvc.perform(get("/api/v1/me/employments/{id}/guide", employmentId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("SCAN"))
                .andExpect(jsonPath("$.title").value("Сканирование"));

        verify(guideService).guideForEmployment(userId, employmentId);
    }

    private RiderItemResponse itemResponse(boolean purchased) {
        return new RiderItemResponse(
                UUID.randomUUID(),
                "Вода",
                "без газа",
                24,
                "бутылка",
                purchased,
                null,
                null,
                Instant.now(),
                Instant.now()
        );
    }

    private RiderResponse riderResponse(
            UUID concertId,
            RiderStatus status,
            List<RiderItemResponse> items
    ) {
        return new RiderResponse(
                UUID.randomUUID(),
                concertId,
                status,
                new UserSummaryResponse(UUID.randomUUID(), "manager@example.com", "Ivan", "Petrov", null),
                null,
                null,
                items,
                Instant.now(),
                Instant.now()
        );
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
}
