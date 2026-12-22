package sonus.project.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class Stage4MerchIntegrationTest {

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
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User admin;
    private User manager;
    private User seller;
    private User secondSeller;
    private User scanner;
    private User outsider;

    private String adminToken;
    private String managerToken;
    private String sellerToken;
    private String secondSellerToken;
    private String scannerToken;
    private String outsiderToken;

    @BeforeAll
    void setUpActors() {
        admin = seedUser("admin-stage4@example.com", true);
        manager = seedUser("manager-stage4@example.com", false);
        seller = seedUser("seller-stage4@example.com", false);
        secondSeller = seedUser("seller2-stage4@example.com", false);
        scanner = seedUser("scanner-stage4@example.com", false);
        outsider = seedUser("outsider-stage4@example.com", false);

        adminToken = token(admin);
        managerToken = token(manager);
        sellerToken = token(seller);
        secondSellerToken = token(secondSeller);
        scannerToken = token(scanner);
        outsiderToken = token(outsider);
    }

    @Test
    void fullMerchFlowWithStockHistoryAndStats() throws Exception {
        Concert concert = seedConcert(admin, "Merch full flow");
        assign(manager, concert, ConcertRole.MANAGER);
        assign(seller, concert, ConcertRole.MERCH);
        assign(scanner, concert, ConcertRole.SCAN);

        ResponseEntity<String> created = post(
                managerPath(concert, "/items"),
                managerToken,
                map(
                        "name", "Футболка",
                        "description", "Чёрная",
                        "price", new BigDecimal("1500.00"),
                        "availableQuantity", 10
                )
        );
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        UUID itemId = UUID.fromString(json(created).get("id").asText());
        assertThat(json(created).get("availableQuantity").asInt()).isEqualTo(10);

        ResponseEntity<String> items = get(concertPath(concert, "/items"), sellerToken);
        assertThat(items.getStatusCode().value()).isEqualTo(200);
        assertThat(json(items).get(0).get("name").asText()).isEqualTo("Футболка");

        ResponseEntity<String> sale = sell(
                concertPath(concert, "/sell"),
                sellerToken,
                map("items", new Object[]{map("itemId", itemId, "quantity", 3)})
        );
        assertThat(sale.getStatusCode().value()).isEqualTo(201);
        assertThat(json(sale).get("totalAmount").decimalValue()).isEqualByComparingTo("4500.00");
        assertThat(json(sale).get("items").get(0).get("quantity").asInt()).isEqualTo(3);
        assertThat(json(sale).get("seller").get("email").asText())
                .isEqualTo("seller-stage4@example.com");

        ResponseEntity<String> tooMany = sell(
                concertPath(concert, "/sell"),
                sellerToken,
                map("items", new Object[]{map("itemId", itemId, "quantity", 8)})
        );
        assertThat(tooMany.getStatusCode().value()).isEqualTo(409);
        assertThat(json(tooMany).get("code").asText()).isEqualTo("MERCH_OUT_OF_STOCK");

        ResponseEntity<String> itemsAfterSale = get(concertPath(concert, "/items"), sellerToken);
        assertThat(json(itemsAfterSale).get(0).get("availableQuantity").asInt()).isEqualTo(7);

        ResponseEntity<String> sellerOperations = get(
                concertPath(concert, "/operations"),
                sellerToken
        );
        assertThat(sellerOperations.getStatusCode().value()).isEqualTo(200);
        assertThat(json(sellerOperations)).hasSize(1);
        assertThat(json(sellerOperations).get(0).get("items").get(0).get("name").asText())
                .isEqualTo("Футболка");

        ResponseEntity<String> managerOperations = get(
                concertPath(concert, "/operations"),
                managerToken
        );
        assertThat(managerOperations.getStatusCode().value()).isEqualTo(200);
        assertThat(json(managerOperations)).hasSize(1);

        ResponseEntity<String> stats = get(concertPath(concert, "/stats"), sellerToken);
        assertThat(stats.getStatusCode().value()).isEqualTo(200);
        assertMerchStats(stats, 1, 3, 7, 1, "4500.00");
    }

    @Test
    void repeatedSaleWithSameIdempotencyKeyIsNotDuplicated() throws Exception {
        Concert concert = seedConcert(admin, "Merch idempotency");
        assign(manager, concert, ConcertRole.MANAGER);
        assign(seller, concert, ConcertRole.MERCH);
        UUID itemId = createItem(concert, managerToken, "Худи", "2000.00", 5);

        String key = UUID.randomUUID().toString();
        Object body = map("items", new Object[]{map("itemId", itemId, "quantity", 2)});

        ResponseEntity<String> first = exchange(
                HttpMethod.POST,
                concertPath(concert, "/sell"),
                sellerToken,
                body,
                key
        );
        assertThat(first.getStatusCode().value()).isEqualTo(201);
        String operationId = json(first).get("id").asText();

        ResponseEntity<String> repeated = exchange(
                HttpMethod.POST,
                concertPath(concert, "/sell"),
                sellerToken,
                body,
                key
        );
        assertThat(repeated.getStatusCode().value()).isEqualTo(201);
        assertThat(json(repeated).get("id").asText()).isEqualTo(operationId);

        ResponseEntity<String> items = get(concertPath(concert, "/items"), sellerToken);
        assertThat(json(items).get(0).get("availableQuantity").asInt()).isEqualTo(3);
        assertMerchStats(
                get(concertPath(concert, "/stats"), sellerToken),
                1,
                2,
                3,
                1,
                "4000.00"
        );

        ResponseEntity<String> conflicting = exchange(
                HttpMethod.POST,
                concertPath(concert, "/sell"),
                sellerToken,
                map("items", new Object[]{map("itemId", itemId, "quantity", 3)}),
                key
        );
        assertThat(conflicting.getStatusCode().value()).isEqualTo(409);
        assertThat(json(conflicting).get("code").asText()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    void sellerSeesOwnOperationsWhileManagerSeesAll() throws Exception {
        Concert concert = seedConcert(admin, "Merch scoping");
        assign(manager, concert, ConcertRole.MANAGER);
        assign(seller, concert, ConcertRole.MERCH);
        assign(secondSeller, concert, ConcertRole.MERCH);

        UUID itemId = createItem(concert, managerToken, "Значок", "100.00", 10);

        assertThat(sell(
                concertPath(concert, "/sell"),
                sellerToken,
                map("items", new Object[]{map("itemId", itemId, "quantity", 1)})
        ).getStatusCode().value()).isEqualTo(201);

        assertThat(sell(
                concertPath(concert, "/sell"),
                secondSellerToken,
                map("items", new Object[]{map("itemId", itemId, "quantity", 2)})
        ).getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> sellerOperations = get(
                concertPath(concert, "/operations"),
                sellerToken
        );
        assertThat(json(sellerOperations)).hasSize(1);
        assertThat(json(sellerOperations).get(0).get("items").get(0).get("quantity").asInt())
                .isEqualTo(1);

        ResponseEntity<String> managerOperations = get(
                concertPath(concert, "/operations"),
                managerToken
        );
        assertThat(json(managerOperations)).hasSize(2);

        ResponseEntity<String> stats = get(concertPath(concert, "/stats"), managerToken);
        assertMerchStats(stats, 1, 3, 7, 2, "300.00");
    }

    @Test
    void concurrentSalesCannotOversellLastUnit() throws Exception {
        Concert concert = seedConcert(admin, "Merch concurrency");
        assign(manager, concert, ConcertRole.MANAGER);
        assign(seller, concert, ConcertRole.MERCH);
        UUID itemId = createItem(concert, managerToken, "Последняя футболка", "1000.00", 1);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<ResponseEntity<String>> first = executor.submit(() -> sellConcurrently(
                    concert,
                    itemId,
                    ready,
                    start
            ));
            Future<ResponseEntity<String>> second = executor.submit(() -> sellConcurrently(
                    concert,
                    itemId,
                    ready,
                    start
            ));

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Integer> statuses = List.of(
                    first.get(30, TimeUnit.SECONDS).getStatusCode().value(),
                    second.get(30, TimeUnit.SECONDS).getStatusCode().value()
            );
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            executor.shutdownNow();
        }

        ResponseEntity<String> items = get(concertPath(concert, "/items"), sellerToken);
        assertThat(json(items).get(0).get("availableQuantity").asInt()).isZero();

        ResponseEntity<String> stats = get(concertPath(concert, "/stats"), sellerToken);
        assertMerchStats(stats, 1, 1, 0, 1, "1000.00");
    }

    @Test
    void concurrentRetriesWithSameIdempotencyKeyProduceSingleOperation() throws Exception {
        Concert concert = seedConcert(admin, "Merch idempotency concurrency");
        assign(manager, concert, ConcertRole.MANAGER);
        assign(seller, concert, ConcertRole.MERCH);
        UUID itemId = createItem(concert, managerToken, "Кепка", "500.00", 5);
        String key = UUID.randomUUID().toString();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<ResponseEntity<String>> sale = () -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Не дождались старта параллельных продаж");
                }
                return exchange(
                        HttpMethod.POST,
                        concertPath(concert, "/sell"),
                        sellerToken,
                        map("items", new Object[]{map("itemId", itemId, "quantity", 2)}),
                        key
                );
            };
            Future<ResponseEntity<String>> first = executor.submit(sale);
            Future<ResponseEntity<String>> second = executor.submit(sale);

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            ResponseEntity<String> firstResponse = first.get(30, TimeUnit.SECONDS);
            ResponseEntity<String> secondResponse = second.get(30, TimeUnit.SECONDS);
            assertThat(firstResponse.getStatusCode().value()).isEqualTo(201);
            assertThat(secondResponse.getStatusCode().value()).isEqualTo(201);
            assertThat(json(firstResponse).get("id").asText())
                    .isEqualTo(json(secondResponse).get("id").asText());
        } finally {
            executor.shutdownNow();
        }

        ResponseEntity<String> items = get(concertPath(concert, "/items"), sellerToken);
        assertThat(json(items).get(0).get("availableQuantity").asInt()).isEqualTo(3);
        assertMerchStats(
                get(concertPath(concert, "/stats"), sellerToken),
                1,
                2,
                3,
                1,
                "1000.00"
        );
    }

    @Test
    void itemFromAnotherConcertIsNotFound() throws Exception {
        Concert first = seedConcert(admin, "Merch scope first");
        Concert second = seedConcert(admin, "Merch scope second");
        assign(manager, first, ConcertRole.MANAGER);
        assign(seller, first, ConcertRole.MERCH);
        assign(seller, second, ConcertRole.MERCH);

        UUID firstItem = createItem(first, managerToken, "Товар", "50.00", 5);

        ResponseEntity<String> response = sell(
                concertPath(second, "/sell"),
                sellerToken,
                map("items", new Object[]{map("itemId", firstItem, "quantity", 1)})
        );

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(json(response).get("code").asText()).isEqualTo("MERCH_ITEM_NOT_FOUND");
    }

    @Test
    void merchAuthorizationRunsBeforeEntityLookupAndRequiresSellerRole() throws Exception {
        Concert concert = seedConcert(admin, "Merch authorization");
        assign(scanner, concert, ConcertRole.SCAN);
        assign(seller, concert, ConcertRole.MERCH);

        ResponseEntity<String> scannerItems = get(concertPath(concert, "/items"), scannerToken);
        assertThat(scannerItems.getStatusCode().value()).isEqualTo(403);
        assertThat(json(scannerItems).get("code").asText()).isEqualTo("ACCESS_DENIED");

        ResponseEntity<String> outsiderSale = sell(
                "/api/v1/concerts/" + UUID.randomUUID() + "/merch/sell",
                outsiderToken,
                map("items", new Object[]{
                        map("itemId", UUID.randomUUID(), "quantity", 1)
                })
        );
        assertThat(outsiderSale.getStatusCode().value()).isEqualTo(403);
        assertThat(json(outsiderSale).get("code").asText()).isEqualTo("NOT_ASSIGNED");

        ResponseEntity<String> buyerSale = post(
                managerPath(concert, "/items"),
                sellerToken,
                map("name", "Чужая попытка", "price", 1, "availableQuantity", 1)
        );
        assertThat(buyerSale.getStatusCode().value()).isEqualTo(403);
        assertThat(json(buyerSale).get("code").asText()).isEqualTo("ACCESS_DENIED");
    }

    @Test
    void databasePreventsNegativeStock() throws Exception {
        Concert concert = seedConcert(admin, "Merch constraint");
        assign(manager, concert, ConcertRole.MANAGER);
        UUID itemId = createItem(concert, managerToken, "Товар", "10.00", 5);

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE merch_items SET available_quantity = -1, updated_at = ? WHERE id = ?",
                now,
                itemId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void soldItemCannotBeDeleted() throws Exception {
        Concert concert = seedConcert(admin, "Merch delete");
        assign(manager, concert, ConcertRole.MANAGER);
        UUID itemId = createItem(concert, managerToken, "Проданный товар", "100.00", 5);

        assertThat(sell(
                concertPath(concert, "/sell"),
                managerToken,
                map("items", new Object[]{map("itemId", itemId, "quantity", 1)})
        ).getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> response = exchange(
                HttpMethod.DELETE,
                managerPath(concert, "/items/" + itemId),
                managerToken,
                null
        );

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(json(response).get("code").asText()).isEqualTo("MERCH_ITEM_IN_USE");
    }

    private ResponseEntity<String> sellConcurrently(
            Concert concert,
            UUID itemId,
            CountDownLatch ready,
            CountDownLatch start
    ) throws Exception {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Не дождались старта параллельных продаж");
        }
        return sell(
                concertPath(concert, "/sell"),
                sellerToken,
                map("items", new Object[]{map("itemId", itemId, "quantity", 1)})
        );
    }

    private UUID createItem(
            Concert concert,
            String token,
            String name,
            String price,
            int quantity
    ) throws Exception {
        ResponseEntity<String> response = post(
                managerPath(concert, "/items"),
                token,
                map(
                        "name", name,
                        "price", new BigDecimal(price),
                        "availableQuantity", quantity
                )
        );
        assertThat(response.getStatusCode().value())
                .as("создание товара: %s", response.getBody())
                .isEqualTo(201);
        return UUID.fromString(json(response).get("id").asText());
    }

    private User seedUser(String email, boolean admin) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName("Stage");
        user.setLastName("Four");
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

    private void assign(User user, Concert concert, ConcertRole role) {
        Employment employment = new Employment();
        employment.setUser(user);
        employment.setConcert(concert);
        employment.setRole(role);
        employment.setStatus(EmploymentStatus.ACTIVE);
        employmentRepository.saveAndFlush(employment);
    }

    private String concertPath(Concert concert, String suffix) {
        return "/api/v1/concerts/" + concert.getId() + "/merch" + suffix;
    }

    private String managerPath(Concert concert, String suffix) {
        return "/api/v1/manager/concerts/" + concert.getId() + "/merch" + suffix;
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

    private void assertMerchStats(
            ResponseEntity<String> response,
            long itemsTotal,
            long itemsSold,
            long itemsRemaining,
            long operationsCount,
            String revenue
    ) throws Exception {
        JsonNode body = json(response);
        assertThat(body.get("itemsTotal").asLong()).isEqualTo(itemsTotal);
        assertThat(body.get("itemsSold").asLong()).isEqualTo(itemsSold);
        assertThat(body.get("itemsRemaining").asLong()).isEqualTo(itemsRemaining);
        assertThat(body.get("operationsCount").asLong()).isEqualTo(operationsCount);
        assertThat(body.get("revenue").decimalValue()).isEqualByComparingTo(revenue);
    }

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length; index += 2) {
            result.put((String) keyValues[index], keyValues[index + 1]);
        }
        return result;
    }
}
