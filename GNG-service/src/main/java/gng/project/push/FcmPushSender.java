package gng.project.push;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@ConditionalOnProperty(prefix = "app.push", name = "enabled", havingValue = "true")
public class FcmPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(FcmPushSender.class);
    private static final String SEND_URI = "https://fcm.googleapis.com";

    private final String configuredProjectId;
    private final FcmAccessTokenProvider tokenProvider;
    private final RestClient restClient;
    private final MeterRegistry meterRegistry;
    private final AtomicBoolean missingProjectIdLogged = new AtomicBoolean();

    public FcmPushSender(
            PushProperties properties,
            FcmAccessTokenProvider tokenProvider,
            RestClient.Builder restClientBuilder,
            MeterRegistry meterRegistry
    ) {
        // Ничего не падает на старте: без корректных настроек push просто
        // пропускается, а приложение продолжает работать.
        this.configuredProjectId = properties.fcm() == null ? null : properties.fcm().projectId();
        this.tokenProvider = tokenProvider;
        this.meterRegistry = meterRegistry;
        this.restClient = restClientBuilder.baseUrl(SEND_URI).build();
        if (properties.fcm() == null) {
            log.warn("PUSH_ENABLED=true, но app.push.fcm не задан: push будет пропускаться");
        }
    }

    @Override
    public SendResult send(PushMessage message) {
        try {
            String projectId = projectId();
            if (projectId == null || projectId.isBlank()) {
                if (missingProjectIdLogged.compareAndSet(false, true)) {
                    log.warn("Не задан FCM_PROJECT_ID и в FCM_CREDENTIALS_JSON нет project_id: push пропускается");
                }
                return SendResult.SKIPPED;
            }
            String token = tokenProvider.accessToken();
            restClient.post()
                    .uri("/v1/projects/{projectId}/messages:send", projectId)
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("message", payload(message)))
                    .retrieve()
                    .toBodilessEntity();
            meterRegistry.counter("push.fcm.sent").increment();
            return SendResult.SENT;
        } catch (RestClientResponseException exception) {
            if (isInvalidToken(exception.getResponseBodyAsString())) {
                meterRegistry.counter("push.fcm.invalid_token").increment();
                return SendResult.INVALID_TOKEN;
            }
            log.warn(
                    "FCM отклонил push (status={})",
                    exception.getStatusCode().value()
            );
            meterRegistry.counter("push.fcm.failed").increment();
            return SendResult.SKIPPED;
        } catch (Exception exception) {
            log.warn("Ошибка отправки push через FCM", exception);
            meterRegistry.counter("push.fcm.failed").increment();
            return SendResult.SKIPPED;
        }
    }

    private String projectId() {
        if (configuredProjectId != null && !configuredProjectId.isBlank()) {
            return configuredProjectId;
        }
        return tokenProvider.projectId();
    }

    private Map<String, Object> payload(PushMessage message) {
        Map<String, Object> data = new LinkedHashMap<>(message.data());
        data.put("title", truncate(message.title(), 120));
        data.put("body", truncate(message.body(), 180));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("token", message.token());
        payload.put("data", data);
        payload.put("android", Map.of("priority", "high"));
        return payload;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }

    private boolean isInvalidToken(String responseBody) {
        if (responseBody == null) {
            return false;
        }
        String body = responseBody.toUpperCase(Locale.ROOT);
        return body.contains("UNREGISTERED") || body.contains("NOT_REGISTERED");
    }
}
