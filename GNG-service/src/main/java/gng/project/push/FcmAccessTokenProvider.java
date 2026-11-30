package gng.project.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

@Component
@ConditionalOnProperty(prefix = "app.push", name = "enabled", havingValue = "true")
public class FcmAccessTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(FcmAccessTokenProvider.class);
    private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";
    private static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

    private final RestClient restClient;
    private final PushProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final MeterRegistry meterRegistry;
    private final AtomicReference<CachedToken> cached = new AtomicReference<>();
    private final AtomicReference<Credentials> loadedCredentials = new AtomicReference<>();

    @Autowired
    public FcmAccessTokenProvider(
            PushProperties properties,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry
    ) {
        this(properties, restClientBuilder, objectMapper, meterRegistry, Clock.systemUTC());
    }

    FcmAccessTokenProvider(
            PushProperties properties,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry,
            Clock clock
    ) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
        this.restClient = restClientBuilder.baseUrl(TOKEN_URI).build();
    }

    public String accessToken() {
        CachedToken current = cached.get();
        if (current != null && clock.instant().isBefore(current.expiresAt().minusSeconds(60))) {
            return current.token();
        }
        synchronized (this) {
            current = cached.get();
            if (current != null && clock.instant().isBefore(current.expiresAt().minusSeconds(60))) {
                return current.token();
            }
            return refresh();
        }
    }

    /**
     * Идентификатор проекта из service account JSON. Позволяет не задавать
     * FCM_PROJECT_ID вручную: в ключе Firebase он уже есть.
     */
    String projectId() {
        return credentials().projectId();
    }

    private String refresh() {
        Credentials credentials = credentials();

        String assertion;
        try {
            assertion = createAssertion(credentials.clientEmail(), credentials.privateKey(), clock.instant());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Не удалось подписать FCM assertion", exception);
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
        form.add("assertion", assertion);

        @SuppressWarnings("unchecked")
        Map<String, Object> response = restClient.post()
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        if (response == null || response.get("access_token") == null) {
            throw new IllegalStateException("FCM не вернул access_token");
        }

        Object expiresIn = response.get("expires_in");
        long seconds = expiresIn instanceof Number number ? number.longValue() : 3600L;
        CachedToken next = new CachedToken(
                response.get("access_token").toString(),
                clock.instant().plusSeconds(seconds)
        );
        cached.set(next);
        meterRegistry.counter("push.fcm.token_refreshed").increment();
        return next.token();
    }

    /**
     * Учётные данные читаются лениво: ошибка в FCM_CREDENTIALS_JSON не должна
     * валить весь backend при старте. В этом случае push просто не отправится,
     * а в логе останется понятное предупреждение.
     */
    private Credentials credentials() {
        Credentials current = loadedCredentials.get();
        if (current != null) {
            return current;
        }
        synchronized (this) {
            current = loadedCredentials.get();
            if (current != null) {
                return current;
            }
            Credentials parsed = parse(properties.fcm());
            loadedCredentials.set(parsed);
            return parsed;
        }
    }

    private Credentials parse(PushProperties.Fcm fcm) {
        if (fcm == null) {
            throw new IllegalStateException("Для push задайте app.push.fcm");
        }
        String raw = loadCredentials(fcm);
        try {
            JsonNode root = objectMapper.readTree(raw);
            Credentials parsed = new Credentials(
                    require(root, "client_email"),
                    readPrivateKey(require(root, "private_key")),
                    optionalText(root, "project_id")
            );
            log.info(
                    "FCM-учётные данные загружены: client_email={}, project_id={}",
                    parsed.clientEmail(),
                    parsed.projectId()
            );
            return parsed;
        } catch (IOException | GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Некорректные FCM-учётные данные: " + exception.getMessage(),
                    exception
            );
        }
    }

    private String loadCredentials(PushProperties.Fcm fcm) {
        if (fcm.credentialsJson() != null && !fcm.credentialsJson().isBlank()) {
            return fcm.credentialsJson();
        }
        if (fcm.credentialsPath() != null && !fcm.credentialsPath().isBlank()) {
            try {
                return Files.readString(Path.of(fcm.credentialsPath()), StandardCharsets.UTF_8);
            } catch (IOException exception) {
                throw new IllegalStateException("Не удалось прочитать FCM-учётные данные", exception);
            }
        }
        throw new IllegalStateException(
                "Задайте FCM_CREDENTIALS_JSON или FCM_CREDENTIALS_PATH при PUSH_ENABLED=true"
        );
    }

    private PrivateKey readPrivateKey(String privateKeyPem) throws GeneralSecurityException {
        String pem = privateKeyPem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] keyBytes = Base64.getDecoder().decode(pem);
        return KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
    }

    private String createAssertion(String clientEmail, PrivateKey privateKey, Instant now)
            throws GeneralSecurityException {
        return Jwts.builder()
                .issuer(clientEmail)
                .claim("aud", TOKEN_URI)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(3600)))
                .claim("scope", SCOPE)
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    private String require(JsonNode root, String field) {
        String value = optionalText(root, field);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("В FCM-учётных данных отсутствует " + field);
        }
        return value;
    }

    private String optionalText(JsonNode root, String field) {
        JsonNode value = root.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asText();
    }

    static SimpleClientHttpRequestFactory requestFactory(long timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeout = (int) Math.max(1, Math.min(timeoutMs, Integer.MAX_VALUE));
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return factory;
    }

    private record Credentials(String clientEmail, PrivateKey privateKey, String projectId) {
    }

    private record CachedToken(String token, Instant expiresAt) {
    }
}
