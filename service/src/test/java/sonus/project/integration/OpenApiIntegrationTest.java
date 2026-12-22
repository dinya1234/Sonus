package sonus.project.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.entity.User;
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
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OpenApiIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String employeeToken;

    @BeforeAll
    void setUpActors() {
        adminToken = token(seedUser("openapi-admin@example.com", true));
        employeeToken = token(seedUser("openapi-employee@example.com", false));
    }

    @Test
    void adminReceivesOpenApiSpecWithBearerSchemeAndRestPaths() throws Exception {
        ResponseEntity<String> response = request("/v3/api-docs", adminToken);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        JsonNode spec = objectMapper.readTree(response.getBody());
        assertThat(spec.path("openapi").asText()).startsWith("3.");
        assertThat(spec.path("info").path("title").asText()).isEqualTo("Sonus Service API");
        assertThat(spec.path("components").path("securitySchemes")
                .path("bearerAuth").path("scheme").asText()).isEqualTo("bearer");

        JsonNode paths = spec.path("paths");
        assertThat(paths.has("/api/v1/auth/login")).isTrue();
        assertThat(paths.has("/api/v1/users/me")).isTrue();
        assertThat(paths.has("/actuator/health")).isFalse();
    }

    @Test
    void adminOpensSwaggerUi() {
        ResponseEntity<String> response = request("/swagger-ui.html", adminToken);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("Swagger UI");
    }

    @Test
    void nonAdminCannotReadSpec() throws Exception {
        ResponseEntity<String> response = request("/v3/api-docs", employeeToken);

        assertThat(response.getStatusCode().value()).isEqualTo(403);
        assertThat(objectMapper.readTree(response.getBody()).path("code").asText())
                .isEqualTo("ACCESS_DENIED");
    }

    @Test
    void anonymousCannotReadSpec() {
        ResponseEntity<String> response = rest.getForEntity("/v3/api-docs", String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(401);
    }

    private User seedUser(String email, boolean admin) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName("Open");
        user.setLastName("Api");
        user.setAdmin(admin);
        return userRepository.saveAndFlush(user);
    }

    private String token(User user) {
        return jwtService.createAccessToken(user.getId()).value();
    }

    private ResponseEntity<String> request(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
