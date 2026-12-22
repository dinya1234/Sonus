package sonus.project.controller;

import sonus.project.dto.merch.MerchItemResponse;
import sonus.project.dto.merch.MerchOperationItemResponse;
import sonus.project.dto.merch.MerchOperationResponse;
import sonus.project.dto.merch.MerchStatsResponse;
import sonus.project.dto.merch.SellMerchRequest;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.repository.UserRepository;
import sonus.project.security.CurrentUserService;
import sonus.project.security.JwtService;
import sonus.project.security.RestAccessDeniedHandler;
import sonus.project.security.RestAuthenticationEntryPoint;
import sonus.project.security.SecurityConfig;
import sonus.project.security.SecurityProblemWriter;
import sonus.project.service.MerchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({MerchController.class, ManagerMerchController.class})
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class MerchControllersTest {

    private static final String AUTHORIZATION = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private MerchService merchService;

    @Test
    void merchEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/concerts/{concertId}/merch/items", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void sellerListsItems() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(merchService.listItems(userId, concertId)).thenReturn(List.of(
                new MerchItemResponse(
                        UUID.randomUUID(),
                        "Футболка",
                        null,
                        new BigDecimal("1500.00"),
                        10,
                        null,
                        Instant.now(),
                        Instant.now()
                )
        ));

        mockMvc.perform(get("/api/v1/concerts/{concertId}/merch/items", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Футболка"))
                .andExpect(jsonPath("$[0].availableQuantity").value(10));

        verify(merchService).listItems(userId, concertId);
    }

    @Test
    void sellerSellsItems() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(merchService.sell(eq(userId), eq(concertId), anyString(), any(SellMerchRequest.class)))
                .thenReturn(new MerchOperationResponse(
                        UUID.randomUUID(),
                        concertId,
                        new UserSummaryResponse(userId, "test@example.com", "Ivan", "Petrov", null),
                        new BigDecimal("300.00"),
                        List.of(new MerchOperationItemResponse(
                                UUID.randomUUID(),
                                "Футболка",
                                2,
                                new BigDecimal("150.00"),
                                new BigDecimal("300.00")
                        )),
                        Instant.now()
                ));

        mockMvc.perform(post("/api/v1/concerts/{concertId}/merch/sell", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .header("Idempotency-Key", "sale-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": [{"itemId": "6f1f1c5e-6f2a-4f4e-9c3a-1234567890ab", "quantity": 2}]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(300.00))
                .andExpect(jsonPath("$.items[0].quantity").value(2));

        verify(merchService).sell(
                eq(userId),
                eq(concertId),
                eq("sale-key"),
                any(SellMerchRequest.class)
        );
    }

    @Test
    void sellRequiresIdempotencyKeyHeader() throws Exception {
        authenticate();
        UUID concertId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/concerts/{concertId}/merch/sell", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": [{"itemId": "6f1f1c5e-6f2a-4f4e-9c3a-1234567890ab", "quantity": 2}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void sellRejectsEmptyItems() throws Exception {
        authenticate();
        UUID concertId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/concerts/{concertId}/merch/sell", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .header("Idempotency-Key", "sale-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": []}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void sellerReadsOperationsAndStats() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(merchService.listOperations(userId, concertId)).thenReturn(List.of());
        when(merchService.stats(userId, concertId)).thenReturn(
                new MerchStatsResponse(concertId, 2, 3, 7, 1, new BigDecimal("500.00"))
        );

        mockMvc.perform(get("/api/v1/concerts/{concertId}/merch/operations", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/v1/concerts/{concertId}/merch/stats", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemsSold").value(3))
                .andExpect(jsonPath("$.revenue").value(500.00));
    }

    @Test
    void managerCreatesMerchItem() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(merchService.createItem(eq(userId), eq(concertId), any()))
                .thenReturn(new MerchItemResponse(
                        UUID.randomUUID(),
                        "Футболка",
                        null,
                        new BigDecimal("1500.00"),
                        10,
                        null,
                        Instant.now(),
                        Instant.now()
                ));

        mockMvc.perform(post("/api/v1/manager/concerts/{concertId}/merch/items", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Футболка",
                                  "price": 1500.00,
                                  "availableQuantity": 10
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Футболка"));

        verify(merchService).createItem(eq(userId), eq(concertId), any());
    }

    @Test
    void managerDeletesMerchItem() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/manager/concerts/{concertId}/merch/items/{itemId}",
                                concertId, itemId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(merchService).deleteItem(userId, concertId, itemId);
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
