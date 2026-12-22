package sonus.project.controller;

import sonus.project.dto.accesslist.AccessListEntryResponse;
import sonus.project.dto.concert.ConcertStatsResponse;
import sonus.project.dto.ticket.ScanTicketRequest;
import sonus.project.dto.ticket.TicketImportRequest;
import sonus.project.dto.ticket.TicketImportResponse;
import sonus.project.dto.ticket.TicketScanResponse;
import sonus.project.dto.timing.TimingRequest;
import sonus.project.dto.timing.TimingResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.TimingType;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.repository.UserRepository;
import sonus.project.security.CurrentUserService;
import sonus.project.security.JwtService;
import sonus.project.security.RestAccessDeniedHandler;
import sonus.project.security.RestAuthenticationEntryPoint;
import sonus.project.security.SecurityConfig;
import sonus.project.security.SecurityProblemWriter;
import sonus.project.service.AccessListService;
import sonus.project.service.ConcertStatsService;
import sonus.project.service.ConcertTimingService;
import sonus.project.service.TicketService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ScanController.class, ManagerConcertOperationsController.class})
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ConcertOperationsControllersTest {

    private static final String AUTHORIZATION = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TicketService ticketService;

    @MockitoBean
    private AccessListService accessListService;

    @MockitoBean
    private ConcertTimingService timingService;

    @MockitoBean
    private ConcertStatsService statsService;

    @Test
    void scanEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/concerts/{concertId}/scan/stats", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void scannerVerifiesTicketOnBehalfOfCurrentUser() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        TicketScanResponse response = new TicketScanResponse(
                UUID.randomUUID(),
                "N-1",
                true,
                Instant.now(),
                new UserSummaryResponse(userId, "test@example.com", "Ivan", "Petrov", null)
        );
        when(ticketService.scan(eq(userId), eq(concertId), any(ScanTicketRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/concerts/{concertId}/scan/verify", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "N-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value("N-1"))
                .andExpect(jsonPath("$.used").value(true));

        verify(ticketService).scan(eq(userId), eq(concertId), any(ScanTicketRequest.class));
    }

    @Test
    void scannerListsAccessList() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        AccessListEntryResponse response = new AccessListEntryResponse(
                UUID.randomUUID(),
                "Guest",
                null,
                null,
                false,
                null,
                null,
                new UserSummaryResponse(userId, "test@example.com", "Ivan", "Petrov", null),
                Instant.now(),
                Instant.now()
        );
        when(accessListService.listForScanner(userId, concertId)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/concerts/{concertId}/scan/access-list", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Guest"));

        verify(accessListService).listForScanner(userId, concertId);
    }

    @Test
    void scannerChecksAccessListEntry() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID entryId = UUID.randomUUID();
        AccessListEntryResponse response = new AccessListEntryResponse(
                entryId,
                "Guest",
                null,
                null,
                true,
                Instant.now(),
                new UserSummaryResponse(userId, "test@example.com", "Ivan", "Petrov", null),
                new UserSummaryResponse(userId, "test@example.com", "Ivan", "Petrov", null),
                Instant.now(),
                Instant.now()
        );
        when(accessListService.check(userId, concertId, entryId)).thenReturn(response);

        mockMvc.perform(post(
                                "/api/v1/concerts/{concertId}/scan/access-list/{entryId}/check",
                                concertId,
                                entryId
                        )
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.used").value(true));

        verify(accessListService).check(userId, concertId, entryId);
    }

    @Test
    void scannerReadsTimingAndStats() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(timingService.listForScanner(userId, concertId)).thenReturn(List.of(
                new TimingResponse(
                        UUID.randomUUID(),
                        "Doors",
                        null,
                        TimingType.DOORS_OPEN,
                        Instant.now(),
                        null,
                        0,
                        Instant.now(),
                        Instant.now()
                )
        ));
        when(statsService.scanStats(userId, concertId)).thenReturn(
                new ConcertStatsResponse(concertId, 10, 4, 6, 2, 1, 1)
        );

        mockMvc.perform(get("/api/v1/concerts/{concertId}/scan/timing", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("DOORS_OPEN"));

        mockMvc.perform(get("/api/v1/concerts/{concertId}/scan/stats", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketsRemaining").value(6));
    }

    @Test
    void managerCreatesTimingEntry() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        TimingResponse response = new TimingResponse(
                UUID.randomUUID(),
                "Doors",
                null,
                TimingType.DOORS_OPEN,
                Instant.parse("2026-11-03T17:00:00Z"),
                null,
                0,
                Instant.now(),
                Instant.now()
        );
        when(timingService.create(eq(userId), eq(concertId), any(TimingRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/manager/concerts/{concertId}/timing", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Doors",
                                  "type": "DOORS_OPEN",
                                  "startsAt": "2026-11-03T17:00:00Z",
                                  "sortOrder": 0
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("DOORS_OPEN"));

        verify(timingService).create(eq(userId), eq(concertId), any(TimingRequest.class));
    }

    @Test
    void managerImportsTickets() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(ticketService.importTickets(eq(userId), eq(concertId), any(TicketImportRequest.class)))
                .thenReturn(new TicketImportResponse(concertId, 2, 1));

        mockMvc.perform(post("/api/v1/manager/concerts/{concertId}/tickets/import", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tickets": [
                                    {"number": "N-1", "qrCode": "QR-1"},
                                    {"number": "N-2", "qrCode": "QR-2"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(2))
                .andExpect(jsonPath("$.skipped").value(1));
    }

    @Test
    void managerReadsConcertStats() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(statsService.concertStats(userId, concertId)).thenReturn(
                new ConcertStatsResponse(concertId, 10, 4, 6, 2, 1, 1)
        );

        mockMvc.perform(get("/api/v1/manager/concerts/{concertId}/stats", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketsTotal").value(10));

        verify(statsService).concertStats(userId, concertId);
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
