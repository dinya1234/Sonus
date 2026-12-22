package sonus.project.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.entity.AccessListEntry;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.Ticket;
import sonus.project.entity.User;
import sonus.project.repository.AccessListEntryRepository;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.TicketRepository;
import sonus.project.repository.UserRepository;
import sonus.project.security.JwtService;
import sonus.project.support.EmbeddedPostgresDatabase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RiderGuidesDashboardIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
        registry.add("app.storage.root", () -> "target/test-storage");
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ConcertRepository concertRepository;

    @Autowired
    private EmploymentRepository employmentRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private AccessListEntryRepository accessListEntryRepository;

    @Autowired
    private JwtService jwtService;

    private User admin;
    private User manager;
    private User concertAdmin;
    private User scanner;
    private User merchSeller;
    private User photographer;
    private User outsider;

    private String adminToken;
    private String managerToken;
    private String concertAdminToken;
    private String scannerToken;
    private String merchSellerToken;
    private String photographerToken;
    private String outsiderToken;

    @BeforeAll
    void setUpActors() {
        admin = seedUser("admin-rider@example.com", true);
        manager = seedUser("manager-rider@example.com", false);
        concertAdmin = seedUser("concert-admin-rider@example.com", false);
        scanner = seedUser("scanner-rider@example.com", false);
        merchSeller = seedUser("merch-rider@example.com", false);
        photographer = seedUser("photo-rider@example.com", false);
        outsider = seedUser("outsider-rider@example.com", false);

        adminToken = token(admin);
        managerToken = token(manager);
        concertAdminToken = token(concertAdmin);
        scannerToken = token(scanner);
        merchSellerToken = token(merchSeller);
        photographerToken = token(photographer);
        outsiderToken = token(outsider);
    }

    @Test
    void riderLifecycleEnforcesDraftAndConfirmationRules() throws Exception {
        Concert concert = seedConcert(admin, "Rider lifecycle");
        assign(manager, concert, ConcertRole.MANAGER);
        assign(concertAdmin, concert, ConcertRole.CONCERT_ADMIN);
        assign(scanner, concert, ConcertRole.SCAN);

        ResponseEntity<String> missing = get(riderPath(concert), managerToken);
        assertThat(missing.getStatusCode().value()).isEqualTo(404);
        assertThat(json(missing).get("code").asText()).isEqualTo("RIDER_NOT_FOUND");

        UUID waterId = addItem(concert, managerToken, "Вода", 10);
        UUID towelsId = addItem(concert, managerToken, "Полотенца", 2);

        ResponseEntity<String> draft = get(riderPath(concert), concertAdminToken);
        assertThat(draft.getStatusCode().value()).isEqualTo(200);
        assertThat(json(draft).get("status").asText()).isEqualTo("DRAFT");
        assertThat(json(draft).get("items")).hasSize(2);

        ResponseEntity<String> updated = exchange(
                HttpMethod.PUT,
                riderPath(concert) + "/items/" + waterId,
                managerToken,
                map("name", "Вода", "quantity", 12, "unit", "бутылка")
        );
        assertThat(updated.getStatusCode().value()).isEqualTo(200);
        assertThat(json(updated).get("quantity").asInt()).isEqualTo(12);

        assertThat(exchange(
                HttpMethod.DELETE,
                riderPath(concert) + "/items/" + towelsId,
                managerToken,
                null
        ).getStatusCode().value()).isEqualTo(204);

        ResponseEntity<String> scannerForbidden = post(
                riderPath(concert) + "/confirm",
                scannerToken,
                null
        );
        assertThat(scannerForbidden.getStatusCode().value()).isEqualTo(403);
        assertThat(json(scannerForbidden).get("code").asText()).isEqualTo("ACCESS_DENIED");

        assertThat(exchange(
                HttpMethod.DELETE,
                riderPath(concert) + "/items/" + waterId,
                managerToken,
                null
        ).getStatusCode().value()).isEqualTo(204);

        ResponseEntity<String> empty = post(riderPath(concert) + "/confirm", managerToken, null);
        assertThat(empty.getStatusCode().value()).isEqualTo(409);
        assertThat(json(empty).get("code").asText()).isEqualTo("RIDER_EMPTY");

        UUID finalItemId = addItem(concert, managerToken, "Сок", 5);

        ResponseEntity<String> confirmed = post(
                riderPath(concert) + "/confirm",
                managerToken,
                null
        );
        assertThat(confirmed.getStatusCode().value()).isEqualTo(200);
        assertThat(json(confirmed).get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(json(confirmed).get("confirmedBy").get("email").asText())
                .isEqualTo("manager-rider@example.com");
        assertThat(json(confirmed).get("confirmedAt").isNull()).isFalse();

        ResponseEntity<String> editAfterConfirm = post(
                riderPath(concert) + "/items",
                managerToken,
                map("name", "Лёд", "quantity", 3)
        );
        assertThat(editAfterConfirm.getStatusCode().value()).isEqualTo(409);
        assertThat(json(editAfterConfirm).get("code").asText())
                .isEqualTo("RIDER_NOT_EDITABLE");

        ResponseEntity<String> repeatedConfirm = post(
                riderPath(concert) + "/confirm",
                managerToken,
                null
        );
        assertThat(repeatedConfirm.getStatusCode().value()).isEqualTo(409);
        assertThat(json(repeatedConfirm).get("code").asText())
                .isEqualTo("RIDER_ALREADY_CONFIRMED");

        ResponseEntity<String> notFullyPurchased = post(
                riderPath(concert) + "/complete",
                managerToken,
                null
        );
        assertThat(notFullyPurchased.getStatusCode().value()).isEqualTo(409);
        assertThat(json(notFullyPurchased).get("code").asText())
                .isEqualTo("RIDER_NOT_FULLY_PURCHASED");

        ResponseEntity<String> purchased = exchange(
                HttpMethod.PUT,
                riderPath(concert) + "/items/" + finalItemId + "/purchase",
                concertAdminToken,
                map("purchased", true)
        );
        assertThat(purchased.getStatusCode().value()).isEqualTo(200);
        assertThat(json(purchased).get("purchased").asBoolean()).isTrue();
        assertThat(json(purchased).get("purchasedBy").get("email").asText())
                .isEqualTo("concert-admin-rider@example.com");
        assertThat(json(purchased).get("purchasedAt").isNull()).isFalse();

        ResponseEntity<String> afterPurchase = get(riderPath(concert), concertAdminToken);
        assertThat(json(afterPurchase).get("items").get(0).get("purchased").asBoolean())
                .isTrue();

        ResponseEntity<String> completed = post(
                riderPath(concert) + "/complete",
                managerToken,
                null
        );
        assertThat(completed.getStatusCode().value())
                .as("завершение райдера: %s", completed.getBody())
                .isEqualTo(200);
        assertThat(json(completed).get("status").asText()).isEqualTo("COMPLETED");

        ResponseEntity<String> unmarkAfterComplete = exchange(
                HttpMethod.PUT,
                riderPath(concert) + "/items/" + finalItemId + "/purchase",
                concertAdminToken,
                map("purchased", false)
        );
        assertThat(unmarkAfterComplete.getStatusCode().value()).isEqualTo(409);
        assertThat(json(unmarkAfterComplete).get("code").asText()).isEqualTo("RIDER_COMPLETED");

        ResponseEntity<String> repeatedComplete = post(
                riderPath(concert) + "/complete",
                managerToken,
                null
        );
        assertThat(repeatedComplete.getStatusCode().value()).isEqualTo(409);
        assertThat(json(repeatedComplete).get("code").asText())
                .isEqualTo("RIDER_ALREADY_COMPLETED");

        ResponseEntity<String> outsiderResponse = get(riderPath(concert), outsiderToken);
        assertThat(outsiderResponse.getStatusCode().value()).isEqualTo(403);
        assertThat(json(outsiderResponse).get("code").asText()).isEqualTo("NOT_ASSIGNED");
    }

    @Test
    void dashboardShowsOnlySectionsAvailableToRole() throws Exception {
        Concert concert = seedConcert(admin, "Dashboard sections");
        Employment managerEmployment = assign(manager, concert, ConcertRole.MANAGER);
        Employment concertAdminEmployment = assign(
                concertAdmin,
                concert,
                ConcertRole.CONCERT_ADMIN
        );
        Employment scannerEmployment = assign(scanner, concert, ConcertRole.SCAN);
        Employment merchEmployment = assign(merchSeller, concert, ConcertRole.MERCH);
        Employment photographerEmployment = assign(
                photographer,
                concert,
                ConcertRole.PHOTOGRAPHER
        );

        seedTicket(concert, false);
        seedTicket(concert, true);
        seedAccessListEntry(concert);

        UUID merchItemId = createMerchItem(concert);
        ResponseEntity<String> sale = sell(
                "/api/v1/concerts/" + concert.getId() + "/merch/sell",
                merchSellerToken,
                map("items", new Object[]{map("itemId", merchItemId, "quantity", 2)})
        );
        assertThat(sale.getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> managerDashboard = get(
                dashboardPath(managerEmployment),
                managerToken
        );
        assertThat(managerDashboard.getStatusCode().value()).isEqualTo(200);
        JsonNode managerBody = json(managerDashboard);
        assertThat(managerBody.get("role").asText()).isEqualTo("MANAGER");
        assertThat(managerBody.get("tickets").get("total").asLong()).isEqualTo(2);
        assertThat(managerBody.get("tickets").get("scanned").asLong()).isEqualTo(1);
        assertThat(managerBody.get("tickets").get("remaining").asLong()).isEqualTo(1);
        assertThat(managerBody.get("accessList").get("total").asLong()).isEqualTo(1);
        assertThat(managerBody.get("accessList").get("checked").asLong()).isZero();
        assertThat(managerBody.get("merch").get("itemsTotal").asLong()).isEqualTo(1);
        assertThat(managerBody.get("merch").get("itemsSold").asLong()).isEqualTo(2);
        assertThat(managerBody.get("merch").get("itemsRemaining").asLong()).isEqualTo(8);
        assertThat(managerBody.get("merch").get("operationsCount").asLong()).isEqualTo(1);
        assertThat(managerBody.get("merch").get("revenue").decimalValue())
                .isEqualByComparingTo("200.00");
        assertThat(managerBody.get("rider").get("exists").asBoolean()).isFalse();
        assertThat(managerBody.get("rider").get("editable").asBoolean()).isTrue();

        JsonNode concertAdminBody = json(get(
                dashboardPath(concertAdminEmployment),
                concertAdminToken
        ));
        assertThat(concertAdminBody.get("tickets")).isNotNull();
        assertThat(concertAdminBody.get("merch")).isNotNull();
        assertThat(concertAdminBody.get("rider")).isNotNull();

        ResponseEntity<String> scannerDashboard = get(
                dashboardPath(scannerEmployment),
                scannerToken
        );
        JsonNode scannerBody = json(scannerDashboard);
        assertThat(scannerDashboard.getStatusCode().value()).isEqualTo(200);
        assertThat(scannerBody.get("tickets")).isNotNull();
        assertThat(scannerBody.get("accessList")).isNotNull();
        assertThat(scannerBody.get("merch")).isNull();
        assertThat(scannerBody.get("rider")).isNull();

        JsonNode merchBody = json(get(dashboardPath(merchEmployment), merchSellerToken));
        assertThat(merchBody.get("merch")).isNotNull();
        assertThat(merchBody.get("tickets")).isNull();
        assertThat(merchBody.get("accessList")).isNull();
        assertThat(merchBody.get("rider")).isNull();

        JsonNode photographerBody = json(get(
                dashboardPath(photographerEmployment),
                photographerToken
        ));
        assertThat(photographerBody.get("tickets")).isNull();
        assertThat(photographerBody.get("accessList")).isNull();
        assertThat(photographerBody.get("merch")).isNull();
        assertThat(photographerBody.get("rider")).isNull();
    }

    @Test
    void managerPinsConcertDescriptionVisibleToStaffDashboard() throws Exception {
        Concert concert = seedConcert(admin, "Pinned info");
        assign(manager, concert, ConcertRole.MANAGER);
        Employment scannerEmployment = assign(scanner, concert, ConcertRole.SCAN);

        ResponseEntity<String> update = exchange(
                HttpMethod.PUT,
                "/api/v1/manager/concerts/" + concert.getId() + "/pinned-info",
                managerToken,
                map(
                        "pinnedText", "18:00 двери\n19:00 выступление",
                        "contacts", "manager@example.com"
                )
        );
        assertThat(update.getStatusCode().value())
                .as("обновление закреплённого описания: %s", update.getBody())
                .isEqualTo(200);
        JsonNode updateBody = json(update);
        assertThat(updateBody.get("pinnedText").asText()).contains("19:00 выступление");
        assertThat(updateBody.get("contacts").asText()).isEqualTo("manager@example.com");

        JsonNode dashboard = json(get(dashboardPath(scannerEmployment), scannerToken));
        assertThat(dashboard.get("concert").get("pinnedText").asText()).contains("18:00 двери");
        assertThat(dashboard.get("concert").get("contacts").asText())
                .isEqualTo("manager@example.com");
        assertThat(concertRepository.findById(concert.getId()).orElseThrow().getPinnedText())
                .contains("19:00 выступление");

        ResponseEntity<String> outsider = exchange(
                HttpMethod.PUT,
                "/api/v1/manager/concerts/" + concert.getId() + "/pinned-info",
                outsiderToken,
                map("pinnedText", "Чужое описание", "contacts", "outsider@example.com")
        );
        assertThat(outsider.getStatusCode().value()).isEqualTo(403);
        assertThat(json(outsider).get("code").asText()).isEqualTo("NOT_ASSIGNED");
    }

    @Test
    void dashboardHidesOtherAndInactiveEmployments() throws Exception {
        Concert concert = seedConcert(admin, "Dashboard privacy");
        Employment scannedEmployment = assign(scanner, concert, ConcertRole.SCAN);
        assign(manager, concert, ConcertRole.MANAGER);

        ResponseEntity<String> otherUser = get(
                dashboardPath(scannedEmployment),
                managerToken
        );
        assertThat(otherUser.getStatusCode().value()).isEqualTo(404);
        assertThat(json(otherUser).get("code").asText()).isEqualTo("EMPLOYMENT_NOT_FOUND");

        Concert anotherConcert = seedConcert(admin, "Dashboard inactive");
        Employment cancelled = new Employment();
        cancelled.setUser(photographer);
        cancelled.setConcert(anotherConcert);
        cancelled.setRole(ConcertRole.PHOTOGRAPHER);
        cancelled.setStatus(EmploymentStatus.CANCELLED);
        employmentRepository.saveAndFlush(cancelled);

        ResponseEntity<String> inactive = get(
                dashboardPath(cancelled),
                photographerToken
        );
        assertThat(inactive.getStatusCode().value()).isEqualTo(403);
        assertThat(json(inactive).get("code").asText()).isEqualTo("EMPLOYMENT_NOT_ACTIVE");

        ResponseEntity<String> adminWithoutEmployment = get(
                "/api/v1/me/employments/" + UUID.randomUUID() + "/dashboard",
                adminToken
        );
        assertThat(adminWithoutEmployment.getStatusCode().value()).isEqualTo(404);
        assertThat(json(adminWithoutEmployment).get("code").asText())
                .isEqualTo("EMPLOYMENT_NOT_FOUND");
    }

    @Test
    void guideIsAvailableForEachRoleAndHiddenForOthers() throws Exception {
        Concert concert = seedConcert(admin, "Guides");
        Employment managerEmployment = assign(manager, concert, ConcertRole.MANAGER);
        Employment concertAdminEmployment = assign(
                concertAdmin,
                concert,
                ConcertRole.CONCERT_ADMIN
        );
        Employment scannerEmployment = assign(scanner, concert, ConcertRole.SCAN);
        Employment merchEmployment = assign(merchSeller, concert, ConcertRole.MERCH);
        Employment photographerEmployment = assign(
                photographer,
                concert,
                ConcertRole.PHOTOGRAPHER
        );

        assertGuide(managerEmployment, managerToken, "MANAGER");
        assertGuide(concertAdminEmployment, concertAdminToken, "CONCERT_ADMIN");
        assertGuide(scannerEmployment, scannerToken, "SCAN");
        assertGuide(merchEmployment, merchSellerToken, "MERCH");
        assertGuide(photographerEmployment, photographerToken, "PHOTOGRAPHER");

        ResponseEntity<String> otherUser = get(
                guidePath(scannerEmployment),
                managerToken
        );
        assertThat(otherUser.getStatusCode().value()).isEqualTo(404);
        assertThat(json(otherUser).get("code").asText()).isEqualTo("EMPLOYMENT_NOT_FOUND");
    }

    private void assertGuide(Employment employment, String token, String role) throws Exception {
        ResponseEntity<String> response = get(guidePath(employment), token);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        JsonNode body = json(response);
        assertThat(body.get("role").asText()).isEqualTo(role);
        assertThat(body.get("title").asText()).isNotBlank();
        assertThat(body.get("content").asText()).isNotBlank();
    }

    private UUID addItem(Concert concert, String token, String name, int quantity) throws Exception {
        ResponseEntity<String> response = post(
                riderPath(concert) + "/items",
                token,
                map("name", name, "quantity", quantity)
        );
        assertThat(response.getStatusCode().value())
                .as("добавление позиции райдера: %s", response.getBody())
                .isEqualTo(201);
        return UUID.fromString(json(response).get("id").asText());
    }

    private UUID createMerchItem(Concert concert) throws Exception {
        ResponseEntity<String> response = post(
                "/api/v1/manager/concerts/" + concert.getId() + "/merch/items",
                managerToken,
                map(
                        "name", "Футболка",
                        "price", new BigDecimal("100.00"),
                        "availableQuantity", 10
                )
        );
        assertThat(response.getStatusCode().value())
                .as("создание товара мерча: %s", response.getBody())
                .isEqualTo(201);
        return UUID.fromString(json(response).get("id").asText());
    }

    private User seedUser(String email, boolean admin) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName("Rider");
        user.setLastName("Test");
        user.setAdmin(admin);
        return userRepository.saveAndFlush(user);
    }

    private String token(User user) {
        return jwtService.createAccessToken(user.getId()).value();
    }

    private Concert seedConcert(User creator, String title) {
        Concert concert = new Concert();
        concert.setTitle(title);
        concert.setCity("Москва");
        concert.setVenue("Площадка");
        concert.setStartsAt(Instant.now().plus(2, ChronoUnit.DAYS));
        concert.setStatus(ConcertStatus.PUBLISHED);
        concert.setCreatedBy(creator);
        return concertRepository.saveAndFlush(concert);
    }

    private Employment assign(User user, Concert concert, ConcertRole role) {
        Employment employment = new Employment();
        employment.setUser(user);
        employment.setConcert(concert);
        employment.setRole(role);
        employment.setStatus(EmploymentStatus.ACTIVE);
        return employmentRepository.saveAndFlush(employment);
    }

    private void seedTicket(Concert concert, boolean used) {
        Ticket ticket = new Ticket();
        ticket.setConcert(concert);
        ticket.setNumber("T-" + UUID.randomUUID());
        ticket.setQrCode("QR-" + UUID.randomUUID());
        ticket.setUsed(used);
        if (used) {
            ticket.setUsedAt(Instant.now());
            ticket.setScannedBy(scanner);
        }
        ticketRepository.saveAndFlush(ticket);
    }

    private void seedAccessListEntry(Concert concert) {
        AccessListEntry entry = new AccessListEntry();
        entry.setConcert(concert);
        entry.setFullName("Гость");
        entry.setCreatedBy(manager);
        accessListEntryRepository.saveAndFlush(entry);
    }

    private String riderPath(Concert concert) {
        return "/api/v1/concerts/" + concert.getId() + "/rider";
    }

    private String dashboardPath(Employment employment) {
        return "/api/v1/me/employments/" + employment.getId() + "/dashboard";
    }

    private String guidePath(Employment employment) {
        return "/api/v1/me/employments/" + employment.getId() + "/guide";
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, token, null);
    }

    private ResponseEntity<String> post(String path, String token, Object body) {
        return exchange(HttpMethod.POST, path, token, body);
    }

    private ResponseEntity<String> sell(String path, String token, Object body) {
        return exchange(HttpMethod.POST, path, token, body, UUID.randomUUID().toString());
    }

    private ResponseEntity<String> exchange(
            HttpMethod method,
            String path,
            String token,
            Object body
    ) {
        return exchange(method, path, token, body, null);
    }

    private ResponseEntity<String> exchange(
            HttpMethod method,
            String path,
            String token,
            Object body,
            String idempotencyKey
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        if (body != null) {
            headers.setContentType(MediaType.APPLICATION_JSON);
        }
        if (idempotencyKey != null) {
            headers.set("Idempotency-Key", idempotencyKey);
        }
        try {
            String payload = body == null ? null : objectMapper.writeValueAsString(body);
            return rest.exchange(path, method, new HttpEntity<>(payload, headers), String.class);
        } catch (Exception exception) {
            throw new IllegalStateException("Не удалось выполнить запрос " + method + " " + path, exception);
        }
    }

    private JsonNode json(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            map.put((String) values[index], values[index + 1]);
        }
        return map;
    }
}
