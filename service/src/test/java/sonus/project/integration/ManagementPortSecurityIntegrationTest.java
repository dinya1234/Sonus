package sonus.project.integration;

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

import java.io.IOException;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ManagementPortSecurityIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();
    private static final int MANAGEMENT_PORT = freePort();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
        registry.add("management.server.port", () -> MANAGEMENT_PORT);
        registry.add("app.management.public-metrics", () -> "false");
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    private String adminToken;

    @BeforeAll
    void setUpActor() {
        User admin = new User();
        admin.setEmail("management-admin@example.com");
        admin.setPasswordHash("not-used-in-this-test");
        admin.setFirstName("Management");
        admin.setLastName("Admin");
        admin.setAdmin(true);
        adminToken = jwtService.createAccessToken(userRepository.saveAndFlush(admin).getId()).value();
    }

    @Test
    void adminTokenUnlocksManagementMetrics() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(adminToken);

        ResponseEntity<String> response = rest.exchange(
                managementUrl(), HttpMethod.GET, new HttpEntity<>(headers), String.class
        );

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("jvm_memory_used_bytes");
    }

    @Test
    void anonymousCannotReadManagementMetrics() {
        ResponseEntity<String> response = rest.getForEntity(managementUrl(), String.class);

        assertThat(response.getStatusCode().value()).isIn(401, 403);
    }

    private String managementUrl() {
        return "http://localhost:" + MANAGEMENT_PORT + "/actuator/prometheus";
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось выбрать порт для management-теста", exception);
        }
    }
}
