package sonus.project.integration;

import sonus.project.entity.User;
import sonus.project.repository.UserRepository;
import sonus.project.security.JwtService;
import sonus.project.support.EmbeddedPostgresDatabase;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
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
import org.slf4j.MDC;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ObservabilityIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
                registry.add("management.tracing.sampling.probability", () -> "1.0");
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private Tracer tracer;

    private String adminToken;

    @BeforeAll
    void setUpActor() {
        User admin = new User();
        admin.setEmail("observability-admin@example.com");
        admin.setPasswordHash("not-used-in-this-test");
        admin.setFirstName("Obs");
        admin.setLastName("Admin");
        admin.setAdmin(true);
        adminToken = jwtService.createAccessToken(userRepository.saveAndFlush(admin).getId()).value();
    }

    @Test
    void adminReceivesPrometheusMetrics() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(adminToken);
        ResponseEntity<String> response = rest.exchange(
                "/actuator/prometheus", HttpMethod.GET, new HttpEntity<>(headers), String.class
        );

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("jvm_memory_used_bytes");
        assertThat(response.getBody()).contains("application=\"sonus-service\"");
    }

    @Test
    void anonymousCannotReadMetrics() {
        ResponseEntity<String> response = rest.getForEntity("/actuator/prometheus", String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void tracingBridgeWritesTraceIdToMdc() {
        Span span = tracer.nextSpan().name("observability-test").start();
        try (var ignored = tracer.withSpan(span)) {
            assertThat(span.context().traceId()).isNotBlank();
            assertThat(MDC.get("traceId")).isEqualTo(span.context().traceId());
            assertThat(MDC.get("spanId")).isEqualTo(span.context().spanId());
        } finally {
            span.end();
        }
    }
}
