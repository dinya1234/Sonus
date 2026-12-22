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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConcertDocumentsIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();
    private static final Path STORAGE_ROOT = Path.of("target", "test-storage");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
        registry.add("app.storage.root", () -> STORAGE_ROOT.toString());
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

    private User manager;
    private User employee;
    private User outsider;
    private String managerToken;
    private String employeeToken;
    private String outsiderToken;
    private UUID concertId;

    @BeforeAll
    void setUpActors() {
        User admin = seedUser("admin-docs@example.com", true);
        manager = seedUser("manager-docs@example.com", false);
        employee = seedUser("employee-docs@example.com", false);
        outsider = seedUser("outsider-docs@example.com", false);

        Concert concert = new Concert();
        concert.setTitle("Концерт с документами");
        concert.setDescription("Проверка документов");
        concert.setCity("Москва");
        concert.setVenue("Зал");
        concert.setStartsAt(Instant.now().plusSeconds(86_400));
        concert.setStatus(ConcertStatus.PUBLISHED);
        concert.setCreatedBy(admin);
        concertId = concertRepository.saveAndFlush(concert).getId();

        seedEmployment(manager, ConcertRole.MANAGER);
        seedEmployment(employee, ConcertRole.SCAN);

        managerToken = token(manager);
        employeeToken = token(employee);
        outsiderToken = token(outsider);
    }

    @Test
    void tableAndFileDocumentsAreVisibleToAssignedStaffOnly() throws Exception {
        JsonNode table = json(postJson(
                "/api/v1/manager/concerts/" + concertId + "/documents/table",
                managerToken,
                Map.of("title", "Контакты", "description", "Телефоны", "content", "Иван,+7999")
        ));
        assertThat(table.get("kind").asText()).isEqualTo("TABLE");
        assertThat(table.get("content").asText()).isEqualTo("Иван,+7999");
        assertThat(table.has("url")).isFalse();

        JsonNode file = json(postMultipart(
                "/api/v1/manager/concerts/" + concertId + "/documents/file",
                managerToken,
                "План",
                "plan.csv",
                "a,b,c".getBytes(StandardCharsets.UTF_8)
        ));
        assertThat(file.get("kind").asText()).isEqualTo("FILE");
        assertThat(file.get("fileName").asText()).isEqualTo("plan.csv");
        assertThat(file.get("url").asText()).endsWith("/file");
        UUID fileId = UUID.fromString(file.get("id").asText());

        JsonNode list = json(get("/api/v1/concerts/" + concertId + "/documents", employeeToken));
        assertThat(list).hasSizeGreaterThanOrEqualTo(2);
        assertThat(list.toString()).contains("Контакты").contains("plan.csv").doesNotContain("file_key");

        ResponseEntity<String> fileResponse = get(
                "/api/v1/concerts/" + concertId + "/documents/" + fileId + "/file",
                employeeToken
        );
        assertThat(fileResponse.getStatusCode().value()).isEqualTo(200);
        assertThat(fileResponse.getBody()).isEqualTo("a,b,c");
        assertThat(fileResponse.getHeaders().getContentType().toString()).isEqualTo("text/csv");

        ResponseEntity<String> outsiderResponse = get(
                "/api/v1/concerts/" + concertId + "/documents",
                outsiderToken
        );
        assertThat(outsiderResponse.getStatusCode().value()).isEqualTo(403);
        assertThat(json(outsiderResponse).get("code").asText()).isEqualTo("NOT_ASSIGNED");
    }

    @Test
    void managerUpdatesTableAndDeletesDocumentFileFromStorage() throws Exception {
        JsonNode table = json(postJson(
                "/api/v1/manager/concerts/" + concertId + "/documents/table",
                managerToken,
                Map.of("title", "Схема", "content", "old")
        ));
        UUID tableId = UUID.fromString(table.get("id").asText());
        JsonNode updated = json(putJson(
                "/api/v1/manager/concerts/" + concertId + "/documents/" + tableId,
                managerToken,
                Map.of("title", "Схема", "content", "new", "sortOrder", 2)
        ));
        assertThat(updated.get("content").asText()).isEqualTo("new");
        assertThat(updated.get("sortOrder").asInt()).isEqualTo(2);

        JsonNode file = json(postMultipart(
                "/api/v1/manager/concerts/" + concertId + "/documents/file",
                managerToken,
                "Временный",
                "temporary.pdf",
                "temporary".getBytes(StandardCharsets.UTF_8)
        ));
        UUID fileId = UUID.fromString(file.get("id").asText());
        String fileKey = jdbcTemplate.queryForObject(
                "select file_key from concert_documents where id = ?",
                String.class,
                fileId
        );
        assertThat(Files.exists(STORAGE_ROOT.resolve(fileKey))).isTrue();

        ResponseEntity<String> deleted = exchange(
                "/api/v1/manager/concerts/" + concertId + "/documents/" + fileId,
                HttpMethod.DELETE,
                managerToken,
                null
        );
        assertThat(deleted.getStatusCode().value()).isEqualTo(204);
        assertThat(Files.exists(STORAGE_ROOT.resolve(fileKey))).isFalse();

        ResponseEntity<String> missing = get(
                "/api/v1/concerts/" + concertId + "/documents/" + fileId + "/file",
                employeeToken
        );
        assertThat(missing.getStatusCode().value()).isEqualTo(404);
        assertThat(json(missing).get("code").asText()).isEqualTo("DOCUMENT_NOT_FOUND");
    }

    @Test
    void nonManagerCannotCreateDocument() throws Exception {
        ResponseEntity<String> response = postJson(
                "/api/v1/manager/concerts/" + concertId + "/documents/table",
                employeeToken,
                Map.of("title", "Чужой", "content", "data")
        );
        assertThat(response.getStatusCode().value()).isEqualTo(403);
        assertThat(json(response).get("code").asText()).isEqualTo("ACCESS_DENIED");
        verifyNoDocuments("Чужой");
    }

    private void verifyNoDocuments(String title) throws Exception {
        JsonNode list = json(get("/api/v1/concerts/" + concertId + "/documents", employeeToken));
        assertThat(list.toString()).doesNotContain(title);
    }

    private User seedUser(String email, boolean admin) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName("Doc");
        user.setLastName("Test");
        user.setAdmin(admin);
        return userRepository.saveAndFlush(user);
    }

    private void seedEmployment(User user, ConcertRole role) {
        Employment employment = new Employment();
        employment.setUser(user);
        employment.setConcert(concertRepository.findById(concertId).orElseThrow());
        employment.setRole(role);
        employment.setStatus(EmploymentStatus.ACTIVE);
        employmentRepository.saveAndFlush(employment);
    }

    private String token(User user) {
        return jwtService.createAccessToken(user.getId()).value();
    }

    private ResponseEntity<String> postJson(String path, String token, Object body) {
        return exchange(path, HttpMethod.POST, token, new HttpEntity<>(toJson(body), jsonHeaders(token)));
    }

    private ResponseEntity<String> putJson(String path, String token, Object body) {
        return exchange(path, HttpMethod.PUT, token, new HttpEntity<>(toJson(body), jsonHeaders(token)));
    }

    private ResponseEntity<String> postMultipart(
            String path,
            String token,
            String title,
            String fileName,
            byte[] content
    ) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("title", title);
        ByteArrayResource resource = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType("text/csv"));
        body.add("file", new HttpEntity<>(resource, fileHeaders));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return exchange(path, HttpMethod.POST, token, new HttpEntity<>(body, headers));
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(path, HttpMethod.GET, token, null);
    }

    private ResponseEntity<String> exchange(
            String path,
            HttpMethod method,
            String token,
            HttpEntity<?> entity
    ) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        HttpEntity<?> request = entity != null
                ? new HttpEntity<>(entity.getBody(), merge(headers, entity.getHeaders()))
                : new HttpEntity<>(headers);
        return rest.exchange(URI.create(path), method, request, String.class);
    }

    private HttpHeaders jsonHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private HttpHeaders merge(HttpHeaders auth, HttpHeaders source) {
        HttpHeaders result = new HttpHeaders();
        result.putAll(source);
        result.putAll(auth);
        return result;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private JsonNode json(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
