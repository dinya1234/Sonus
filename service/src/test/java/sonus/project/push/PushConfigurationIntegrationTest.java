package sonus.project.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.support.EmbeddedPostgresDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PushConfigurationIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();
    private static final String CREDENTIALS = credentials();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
        registry.add("app.storage.root", () -> "target/test-storage");
        registry.add("app.push.enabled", () -> "true");
        registry.add("app.push.fcm.project-id", () -> "test-project");
        registry.add("app.push.fcm.credentials-json", () -> CREDENTIALS);
    }

    @Autowired
    private PushSender pushSender;

    @Autowired
    private FcmAccessTokenProvider tokenProvider;

    @Test
    void enabledPushUsesFcmSender() {
        assertThat(pushSender).isInstanceOf(FcmPushSender.class);
        assertThat(tokenProvider).isNotNull();
    }

    private static String credentials() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            String pem = "-----BEGIN PRIVATE KEY-----\n"
                    + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                    .encodeToString(generator.generateKeyPair().getPrivate().getEncoded())
                    + "\n-----END PRIVATE KEY-----\n";
            return new ObjectMapper().writeValueAsString(Map.of(
                    "client_email", "svc@example.iam.gserviceaccount.com",
                    "private_key", pem
            ));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
