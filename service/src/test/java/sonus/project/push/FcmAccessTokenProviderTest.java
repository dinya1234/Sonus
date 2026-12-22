package sonus.project.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayOutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class FcmAccessTokenProviderTest {

    @Test
    void obtainsTokenOnceAndCachesIt() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                .encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        String credentials = new ObjectMapper().writeValueAsString(Map.of(
                "client_email", "svc@example.iam.gserviceaccount.com",
                "private_key", pem
        ));

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess(
                        "{\"access_token\":\"oauth-token\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON
                ));

        FcmAccessTokenProvider provider = new FcmAccessTokenProvider(
                new PushProperties(
                        true,
                        new PushProperties.Fcm("test-project", credentials, null),
                        2000
                ),
                builder,
                new ObjectMapper(),
                new SimpleMeterRegistry()
        );

        assertThat(provider.accessToken()).isEqualTo("oauth-token");
        assertThat(provider.accessToken()).isEqualTo("oauth-token");
        server.verify();
    }

    @Test
    void assertionIsResignedOnEveryTokenRefresh() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                .encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        String credentials = new ObjectMapper().writeValueAsString(Map.of(
                "client_email", "svc@example.iam.gserviceaccount.com",
                "private_key", pem
        ));
        List<String> assertions = new ArrayList<>();
        MutableClock clock = new MutableClock();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(request -> assertions.add(assertionOf(request.getBody())))
                .andRespond(withSuccess(
                        "{\"access_token\":\"first-token\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON
                ));
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(request -> assertions.add(assertionOf(request.getBody())))
                .andRespond(withSuccess(
                        "{\"access_token\":\"second-token\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON
                ));

        FcmAccessTokenProvider provider = new FcmAccessTokenProvider(
                new PushProperties(true, new PushProperties.Fcm("test-project", credentials, null), 2000),
                builder,
                new ObjectMapper(),
                new SimpleMeterRegistry(),
                clock
        );
        assertThat(provider.accessToken()).isEqualTo("first-token");
        clock.advance(Duration.ofHours(2));
        assertThat(provider.accessToken()).isEqualTo("second-token");
        server.verify();

        Map<String, Object> first = payload(assertions.get(0));
        Map<String, Object> second = payload(assertions.get(1));
        assertThat(((Number) second.get("exp")).longValue())
                .isGreaterThan(((Number) first.get("exp")).longValue());
        assertThat(second.get("iss")).isEqualTo("svc@example.iam.gserviceaccount.com");
    }

    private String assertionOf(java.io.OutputStream output) throws java.io.IOException {
        ByteArrayOutputStream body = (ByteArrayOutputStream) output;
        String form = new String(body.toByteArray(), StandardCharsets.UTF_8);
        return URLDecoder.decode(form.substring(form.indexOf("assertion=") + "assertion=".length()),
                StandardCharsets.UTF_8);
    }

    private Map<String, Object> payload(String assertion) throws java.io.IOException {
        String encodedPayload = assertion.split("\\.")[1];
        byte[] json = Base64.getUrlDecoder().decode(encodedPayload);
        return new ObjectMapper().readValue(json, Map.class);
    }

    private static final class MutableClock extends Clock {

        private Instant instant = Instant.parse("2026-01-01T00:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }
    }
}
