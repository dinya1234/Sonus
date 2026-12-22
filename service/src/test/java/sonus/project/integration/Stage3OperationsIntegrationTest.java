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
import sonus.project.repository.ConcertTimingRepository;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class Stage3OperationsIntegrationTest {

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
    private ConcertTimingRepository timingRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User admin;
    private User manager;
    private User scanner;
    private User outsider;

    private String adminToken;
    private String managerToken;
    private String scannerToken;
    private String outsiderToken;

    @BeforeAll
    void setUpActors() {
        admin = seedUser("admin-stage3@example.com", true, false);
        manager = seedUser("manager-stage3@example.com", false, false);
        scanner = seedUser("scanner-stage3@example.com", false, false);
        outsider = seedUser("outsider-stage3@example.com", false, false);

        adminToken = token(admin);
        managerToken = token(manager);
        scannerToken = token(scanner);
        outsiderToken = token(outsider);
    }

    @Test
    void fullTicketAccessListTimingAndStatsFlow() throws Exception {
        Concert concert = seedConcert(admin, ConcertStatus.PUBLISHED, "Full flow");
        assign(manager, concert, ConcertRole.MANAGER);
        assign(scanner, concert, ConcertRole.SCAN);

        ResponseEntity<String> doorsOpen = post(
                managerPath(concert, "/timing"),
                managerToken,
                map(
                        "title", "Открытие входа",
                        "type", "DOORS_OPEN",
                        "startsAt", Instant.now().minus(1, ChronoUnit.HOURS),
                        "sortOrder", 0
                )
        );
        assertThat(doorsOpen.getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> showStart = post(
                managerPath(concert, "/timing"),
                managerToken,
                map(
                        "title", "Начало шоу",
                        "type", "SHOW_START",
                        "startsAt", Instant.now().plus(1, ChronoUnit.HOURS),
                        "sortOrder", 1
                )
        );
        assertThat(showStart.getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> duplicateDoorsOpen = post(
                managerPath(concert, "/timing"),
                managerToken,
                map(
                        "title", "Ещё одно открытие",
                        "type", "DOORS_OPEN",
                        "startsAt", Instant.now().minus(30, ChronoUnit.MINUTES)
                )
        );
        assertThat(duplicateDoorsOpen.getStatusCode().value()).isEqualTo(409);
        assertThat(json(duplicateDoorsOpen).get("code").asText())
                .isEqualTo("TIMING_DOORS_OPEN_EXISTS");

        ResponseEntity<String> imported = post(
                managerPath(concert, "/tickets/import"),
                managerToken,
                map("tickets", new Object[]{
                        map("number", "A-1", "qrCode", "QR-A-1"),
                        map("number", "A-2", "qrCode", "QR-A-2")
                })
        );
        assertThat(imported.getStatusCode().value()).isEqualTo(200);
        assertThat(json(imported).get("imported").asInt()).isEqualTo(2);
        assertThat(json(imported).get("skipped").asInt()).isZero();

        ResponseEntity<String> repeatedImport = post(
                managerPath(concert, "/tickets/import"),
                managerToken,
                map("tickets", new Object[]{
                        map("number", "A-1", "qrCode", "QR-A-1"),
                        map("number", "A-2", "qrCode", "QR-A-2")
                })
        );
        assertThat(repeatedImport.getStatusCode().value()).isEqualTo(200);
        assertThat(json(repeatedImport).get("imported").asInt()).isZero();
        assertThat(json(repeatedImport).get("skipped").asInt()).isEqualTo(2);

        ResponseEntity<String> accessEntry = post(
                managerPath(concert, "/access-list"),
                managerToken,
                map("fullName", "Гость Один", "phone", "+79990000000")
        );
        assertThat(accessEntry.getStatusCode().value()).isEqualTo(201);
        UUID accessEntryId = UUID.fromString(json(accessEntry).get("id").asText());

        ResponseEntity<String> firstScan = post(
                scanPath(concert, "/verify"),
                scannerToken,
                map("code", "QR-A-1")
        );
        assertThat(firstScan.getStatusCode().value()).isEqualTo(200);
        assertThat(json(firstScan).get("used").asBoolean()).isTrue();
        assertThat(json(firstScan).get("scannedBy").get("email").asText())
                .isEqualTo("scanner-stage3@example.com");

        ResponseEntity<String> repeatedScan = post(
                scanPath(concert, "/verify"),
                scannerToken,
                map("code", "QR-A-1")
        );
        assertThat(repeatedScan.getStatusCode().value()).isEqualTo(409);
        assertThat(json(repeatedScan).get("code").asText()).isEqualTo("TICKET_ALREADY_USED");

        ResponseEntity<String> scanByNumber = post(
                scanPath(concert, "/verify"),
                scannerToken,
                map("code", "A-2")
        );
        assertThat(scanByNumber.getStatusCode().value()).isEqualTo(200);

        ResponseEntity<String> unknownTicket = post(
                scanPath(concert, "/verify"),
                scannerToken,
                map("code", "NO-SUCH-CODE")
        );
        assertThat(unknownTicket.getStatusCode().value()).isEqualTo(404);
        assertThat(json(unknownTicket).get("code").asText()).isEqualTo("TICKET_NOT_FOUND");

        ResponseEntity<String> accessList = get(scanPath(concert, "/access-list"), scannerToken);
        assertThat(accessList.getStatusCode().value()).isEqualTo(200);
        assertThat(json(accessList).get(0).get("fullName").asText()).isEqualTo("Гость Один");

        ResponseEntity<String> checked = post(
                scanPath(concert, "/access-list/" + accessEntryId + "/check"),
                scannerToken,
                null
        );
        assertThat(checked.getStatusCode().value()).isEqualTo(200);
        assertThat(json(checked).get("used").asBoolean()).isTrue();
        assertThat(json(checked).get("checkedBy").get("email").asText())
                .isEqualTo("scanner-stage3@example.com");

        ResponseEntity<String> repeatedCheck = post(
                scanPath(concert, "/access-list/" + accessEntryId + "/check"),
                scannerToken,
                null
        );
        assertThat(repeatedCheck.getStatusCode().value()).isEqualTo(409);
        assertThat(json(repeatedCheck).get("code").asText())
                .isEqualTo("ACCESS_LIST_ENTRY_ALREADY_USED");

        ResponseEntity<String> scannerStats = get(scanPath(concert, "/stats"), scannerToken);
        assertThat(scannerStats.getStatusCode().value()).isEqualTo(200);
        assertStats(scannerStats, 2, 2, 0, 1, 1, 0);

        ResponseEntity<String> managerStats = get(managerPath(concert, "/stats"), managerToken);
        assertThat(managerStats.getStatusCode().value()).isEqualTo(200);
        assertStats(managerStats, 2, 2, 0, 1, 1, 0);

        ResponseEntity<String> timing = get(scanPath(concert, "/timing"), scannerToken);
        assertThat(timing.getStatusCode().value()).isEqualTo(200);
        assertThat(timing.getBody()).contains("DOORS_OPEN", "SHOW_START");

        ResponseEntity<String> scannerImport = post(
                managerPath(concert, "/tickets/import"),
                scannerToken,
                map("tickets", new Object[]{map("number", "X", "qrCode", "QX")})
        );
        assertThat(scannerImport.getStatusCode().value()).isEqualTo(403);
        assertThat(json(scannerImport).get("code").asText()).isEqualTo("ACCESS_DENIED");
    }

    @Test
    void scanningIsBlockedUntilDoorsOpen() throws Exception {
        Concert concert = seedConcert(admin, ConcertStatus.PUBLISHED, "Doors future");
        assign(scanner, concert, ConcertRole.SCAN);
        seedTiming(concert, "DOORS_OPEN", Instant.now().plus(1, ChronoUnit.HOURS));
        seedTicket(concert, "B-1", "QR-B-1");

        ResponseEntity<String> response = post(
                scanPath(concert, "/verify"),
                scannerToken,
                map("code", "QR-B-1")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(json(response).get("code").asText()).isEqualTo("SCAN_NOT_OPEN");
    }

    @Test
    void scanningIsRejectedWhenDoorsOpenTimingIsMissing() throws Exception {
        Concert concert = seedConcert(admin, ConcertStatus.PUBLISHED, "No doors time");
        assign(scanner, concert, ConcertRole.SCAN);
        seedTicket(concert, "F-1", "QR-F-1");

        ResponseEntity<String> response = post(
                scanPath(concert, "/verify"),
                scannerToken,
                map("code", "QR-F-1")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(json(response).get("code").asText()).isEqualTo("SCAN_NOT_OPEN");
    }

    @Test
    void scanningIsBlockedForUnpublishedConcert() throws Exception {
        Concert concert = seedConcert(admin, ConcertStatus.DRAFT, "Draft");
        assign(scanner, concert, ConcertRole.SCAN);
        seedTicket(concert, "C-1", "QR-C-1");

        ResponseEntity<String> response = post(
                scanPath(concert, "/verify"),
                scannerToken,
                map("code", "QR-C-1")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(json(response).get("code").asText()).isEqualTo("CONCERT_NOT_ACTIVE");
    }

    @Test
    void ticketLookupIsScopedToConcert() throws Exception {
        Concert first = seedConcert(admin, ConcertStatus.PUBLISHED, "Scope first");
        Concert second = seedConcert(admin, ConcertStatus.PUBLISHED, "Scope second");
        assign(scanner, first, ConcertRole.SCAN);
        assign(scanner, second, ConcertRole.SCAN);
        seedTiming(second, "DOORS_OPEN", Instant.now().minus(1, ChronoUnit.HOURS));
        seedTicket(first, "D-1", "QR-D-1");

        ResponseEntity<String> response = post(
                scanPath(second, "/verify"),
                scannerToken,
                map("code", "QR-D-1")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(json(response).get("code").asText()).isEqualTo("TICKET_NOT_FOUND");
    }

    @Test
    void ticketImportUniquenessIsScopedToConcert() throws Exception {
        Concert first = seedConcert(admin, ConcertStatus.PUBLISHED, "Import first");
        Concert second = seedConcert(admin, ConcertStatus.PUBLISHED, "Import second");
        assign(manager, first, ConcertRole.MANAGER);
        assign(manager, second, ConcertRole.MANAGER);
        seedTicket(first, "E-1", "QR-E-1");

        ResponseEntity<String> firstImport = post(
                managerPath(second, "/tickets/import"),
                managerToken,
                map("tickets", new Object[]{map("number", "E-1", "qrCode", "QR-E-1")})
        );
        assertThat(firstImport.getStatusCode().value()).isEqualTo(200);
        assertThat(json(firstImport).get("imported").asInt()).isEqualTo(1);
        assertThat(json(firstImport).get("skipped").asInt()).isZero();

        ResponseEntity<String> repeatedImport = post(
                managerPath(second, "/tickets/import"),
                managerToken,
                map("tickets", new Object[]{map("number", "E-1", "qrCode", "QR-E-1")})
        );
        assertThat(repeatedImport.getStatusCode().value()).isEqualTo(200);
        assertThat(json(repeatedImport).get("imported").asInt()).isZero();
        assertThat(json(repeatedImport).get("skipped").asInt()).isEqualTo(1);
    }

    @Test
    void databasePreventsDuplicateTicketInsideConcert() {
        Concert concert = seedConcert(admin, ConcertStatus.PUBLISHED, "Ticket unique");
        seedTicket(concert, "G-1", "QR-G-1");

        String insert = """
                INSERT INTO tickets
                    (id, concert_id, number, qr_code, is_used, created_at, updated_at)
                VALUES (?, ?, ?, ?, false, ?, ?)
                """;
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        assertThatThrownBy(() -> jdbcTemplate.update(
                insert,
                UUID.randomUUID(),
                concert.getId(),
                "G-1",
                "QR-G-2",
                now,
                now
        )).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                insert,
                UUID.randomUUID(),
                concert.getId(),
                "G-2",
                "QR-G-1",
                now,
                now
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void authorizationRunsBeforeEntityLookup() throws Exception {
        UUID unknownConcertId = UUID.randomUUID();

        ResponseEntity<String> response = post(
                "/api/v1/concerts/" + unknownConcertId + "/scan/verify",
                outsiderToken,
                map("code", "ANY")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(403);
        assertThat(json(response).get("code").asText()).isEqualTo("NOT_ASSIGNED");
    }

    @Test
    void databasePreventsSecondDoorsOpenRow() {
        Concert concert = seedConcert(admin, ConcertStatus.PUBLISHED, "Index");
        String insert = """
                INSERT INTO concert_timing
                    (id, concert_id, title, type, starts_at, sort_order, created_at, updated_at)
                VALUES (?, ?, ?, 'DOORS_OPEN', ?, 0, ?, ?)
                """;
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        jdbcTemplate.update(insert, UUID.randomUUID(), concert.getId(), "Первое открытие", now, now, now);

        assertThatThrownBy(() -> jdbcTemplate.update(
                insert,
                UUID.randomUUID(),
                concert.getId(),
                "Второе открытие",
                now,
                now,
                now
        )).isInstanceOf(DataIntegrityViolationException.class);

        Integer doorsOpenRows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM concert_timing WHERE concert_id = ? AND type = 'DOORS_OPEN'",
                Integer.class,
                concert.getId()
        );
        assertThat(doorsOpenRows).isEqualTo(1);
    }

    private User seedUser(String email, boolean admin, boolean manager) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName("Stage");
        user.setLastName("Three");
        user.setAdmin(admin);
        user.setManager(manager);
        return userRepository.saveAndFlush(user);
    }

    private String token(User user) {
        return jwtService.createAccessToken(user.getId()).value();
    }

    private Concert seedConcert(User creator, ConcertStatus status, String title) {
        Concert concert = new Concert();
        concert.setTitle(title);
        concert.setCity("Москва");
        concert.setVenue("Площадка");
        concert.setStartsAt(Instant.now().plus(2, ChronoUnit.DAYS));
        concert.setStatus(status);
        concert.setCreatedBy(creator);
        return concertRepository.saveAndFlush(concert);
    }

    private void assign(User user, Concert concert, ConcertRole role) {
        Employment employment = new Employment();
        employment.setUser(user);
        employment.setConcert(concert);
        employment.setRole(role);
        employment.setStatus(EmploymentStatus.ACTIVE);
        employmentRepository.saveAndFlush(employment);
    }

    private void seedTicket(Concert concert, String number, String qrCode) {
        Ticket ticket = new Ticket();
        ticket.setConcert(concert);
        ticket.setNumber(number);
        ticket.setQrCode(qrCode);
        ticket.setUsed(false);
        ticketRepository.saveAndFlush(ticket);
    }

    private void seedTiming(Concert concert, String type, Instant startsAt) {
        sonus.project.entity.ConcertTiming timing = new sonus.project.entity.ConcertTiming();
        timing.setConcert(concert);
        timing.setTitle(type);
        timing.setType(sonus.project.entity.TimingType.valueOf(type));
        timing.setStartsAt(startsAt);
        timing.setSortOrder(0);
        timingRepository.saveAndFlush(timing);
    }

    private String scanPath(Concert concert, String suffix) {
        return "/api/v1/concerts/" + concert.getId() + "/scan" + suffix;
    }

    private String managerPath(Concert concert, String suffix) {
        return "/api/v1/manager/concerts/" + concert.getId() + suffix;
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, token, null);
    }

    private ResponseEntity<String> post(String path, String token, Object body) {
        return exchange(HttpMethod.POST, path, token, body);
    }

    private ResponseEntity<String> exchange(
            HttpMethod method,
            String path,
            String token,
            Object body
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        if (body != null) {
            headers.setContentType(MediaType.APPLICATION_JSON);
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

    private void assertStats(
            ResponseEntity<String> response,
            long ticketsTotal,
            long ticketsScanned,
            long ticketsRemaining,
            long accessListTotal,
            long accessListChecked,
            long accessListRemaining
    ) throws Exception {
        JsonNode body = json(response);
        assertThat(body.get("ticketsTotal").asLong()).isEqualTo(ticketsTotal);
        assertThat(body.get("ticketsScanned").asLong()).isEqualTo(ticketsScanned);
        assertThat(body.get("ticketsRemaining").asLong()).isEqualTo(ticketsRemaining);
        assertThat(body.get("accessListTotal").asLong()).isEqualTo(accessListTotal);
        assertThat(body.get("accessListChecked").asLong()).isEqualTo(accessListChecked);
        assertThat(body.get("accessListRemaining").asLong()).isEqualTo(accessListRemaining);
    }

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length; index += 2) {
            result.put((String) keyValues[index], keyValues[index + 1]);
        }
        return result;
    }
}
