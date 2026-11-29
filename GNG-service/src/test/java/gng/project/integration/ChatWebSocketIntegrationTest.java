package gng.project.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import gng.project.push.PushMessage;
import gng.project.push.PushSender;
import gng.project.support.EmbeddedPostgresDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatWebSocketIntegrationTest {

    private static final String PASSWORD = "password123";

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
        registry.add("app.storage.root", () -> "target/test-storage");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PushSender pushSender;

    private WebSocketStompClient stompClient;
    private StompSession session;
    private final AtomicReference<Throwable> sessionError = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        sessionError.set(null);
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
    }

    @AfterEach
    void tearDown() {
        if (session != null && session.isConnected()) {
            session.disconnect();
        }
        stompClient.stop();
    }

    @Test
    void messageIsDeliveredToChatSubscribers() throws Exception {
        Actor author = register("author-ws@example.com");
        Actor peer = register("peer-ws@example.com");
        UUID chatId = createPrivateChat(author.accessToken(), peer.userId());

        session = connect(author.accessToken());

        BlockingQueue<JsonNode> events = new LinkedBlockingQueue<>();
        session.subscribe("/topic/chats/" + chatId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return JsonNode.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                events.add((JsonNode) payload);
            }
        });

        JsonNode event = null;
        for (int attempt = 0; attempt < 3 && event == null; attempt++) {
            ResponseEntity<String> sent = sendMessage(
                    chatId,
                    author.accessToken(),
                    "Привет из WebSocket-теста"
            );
            assertThat(sent.getStatusCode().value()).isEqualTo(201);
            event = events.poll(10, TimeUnit.SECONDS);
        }

        assertThat(event)
                .as(
                        "событие MESSAGE_CREATED должно прийти подписчику чата; connected=%s, error=%s",
                        session.isConnected(),
                        sessionError.get()
                )
                .isNotNull();
        assertThat(event.get("type").asText()).isEqualTo("MESSAGE_CREATED");
        assertThat(event.get("chatId").asText()).isEqualTo(chatId.toString());
        assertThat(event.get("message").get("text").asText())
                .isEqualTo("Привет из WebSocket-теста");
        assertThat(event.get("message").get("sender").get("id").asText())
                .isEqualTo(author.userId().toString());
    }

    @Test
    void typingAndPresenceEventsAreDeliveredToChatSubscribers() throws Exception {
        Actor author = register("typing-author-ws@example.com");
        Actor peer = register("typing-peer-ws@example.com");
        UUID chatId = createPrivateChat(author.accessToken(), peer.userId());

        StompSession authorSession = connect(author.accessToken());
        session = authorSession;
        BlockingQueue<JsonNode> events = new LinkedBlockingQueue<>();
        subscribe(authorSession, chatId, events);

                        assertThat(sendMessage(chatId, author.accessToken(), "Барьер подписки")
                .getStatusCode().value()).isEqualTo(201);
        awaitEvent(events, "MESSAGE_CREATED");

        StompSession peerSession = connect(peer.accessToken());
        JsonNode online = awaitEvent(events, "USER_ONLINE");
        assertThat(online.get("chatId").asText()).isEqualTo(chatId.toString());
        assertThat(online.get("userId").asText()).isEqualTo(peer.userId().toString());
        assertThat(online.get("online").asBoolean()).isTrue();

        JsonNode initialPresence = getJson(
                "/api/v1/chats/" + chatId + "/presence",
                author.accessToken()
        );
        assertThat(initialPresence).hasSize(2);
        assertThat(initialPresence.toString()).contains(author.userId().toString());
        assertThat(initialPresence.toString()).contains(peer.userId().toString());

        postNoContent(
                "/api/v1/chats/" + chatId + "/typing",
                peer.accessToken(),
                "{\"typing\":true}"
        );
        JsonNode typing = awaitEvent(events, "TYPING_STARTED");
        assertThat(typing.get("chatId").asText()).isEqualTo(chatId.toString());
        assertThat(typing.get("userId").asText()).isEqualTo(peer.userId().toString());

        peerSession.disconnect();
        JsonNode offline = awaitEvent(events, "USER_OFFLINE");
        assertThat(offline.get("userId").asText()).isEqualTo(peer.userId().toString());
        assertThat(offline.get("online").asBoolean()).isFalse();
        JsonNode stopped = awaitEvent(events, "TYPING_STOPPED");
        assertThat(stopped.get("userId").asText()).isEqualTo(peer.userId().toString());

        JsonNode finalPresence = getJson(
                "/api/v1/chats/" + chatId + "/presence",
                author.accessToken()
        );
        for (JsonNode presence : finalPresence) {
            if (presence.get("userId").asText().equals(peer.userId().toString())) {
                assertThat(presence.get("online").asBoolean()).isFalse();
                assertThat(presence.get("lastSeen").isNull()).isFalse();
            }
        }
    }

    @Test
    void newMessageSendsPushToRecipientsButNotAuthor() throws Exception {
        Actor author = register("push-author-ws@example.com");
        Actor peer = register("push-peer-ws@example.com");
        UUID chatId = createPrivateChat(author.accessToken(), peer.userId());

        registerDevice(author.accessToken(), "author-device-token");
        registerDevice(peer.accessToken(), "peer-device-token");

        assertThat(sendMessage(chatId, author.accessToken(), "Push проверка")
                .getStatusCode().value()).isEqualTo(201);

        ArgumentCaptor<PushMessage> captor = ArgumentCaptor.forClass(PushMessage.class);
        verify(pushSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().token()).isEqualTo("peer-device-token");
        assertThat(captor.getValue().body()).isEqualTo("Push проверка");
        assertThat(captor.getValue().data())
                .containsEntry("chatId", chatId.toString())
                .containsEntry("senderId", author.userId().toString())
                .containsEntry("type", "MESSAGE_CREATED");

        JsonNode tokens = getJson(
                "/api/v1/users/me/device-tokens",
                peer.accessToken()
        );
        assertThat(tokens).hasSize(1);
        delete("/api/v1/users/me/device-tokens/" + tokens.get(0).get("id").asText(),
                peer.accessToken());

        assertThat(sendMessage(chatId, author.accessToken(), "После удаления токена")
                .getStatusCode().value()).isEqualTo(201);
        verify(pushSender, times(1)).send(any());
    }

    @Test
    void stompConnectionWithoutTokenIsRejected() {
        StompHeaders headers = new StompHeaders();

        assertThatThrownBy(() -> stompClient
                .connectAsync(
                        "ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(),
                        headers,
                        new StompSessionHandlerAdapter() {
                        }
                )
                .get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class);
    }

    private Actor register(String email) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> response = rest.postForEntity(
                "/api/v1/auth/register",
                new HttpEntity<>(jsonBody(
                        "email", email,
                        "password", PASSWORD,
                        "firstName", "Web",
                        "lastName", "Socket"
                ), headers),
                String.class
        );
        assertThat(response.getStatusCode().value()).isEqualTo(201);

        JsonNode body = objectMapper.readTree(response.getBody());
        return new Actor(
                body.get("accessToken").asText(),
                UUID.fromString(body.get("user").get("id").asText())
        );
    }

    private UUID createPrivateChat(String accessToken, UUID peerUserId) throws Exception {
        JsonNode body = post(
                "/api/v1/chats",
                accessToken,
                jsonBody("type", "PRIVATE", "peerUserId", peerUserId.toString())
        );
        return UUID.fromString(body.get("id").asText());
    }

    private ResponseEntity<String> sendMessage(UUID chatId, String accessToken, String text)
            throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForEntity(
                "/api/v1/chats/" + chatId + "/messages",
                new HttpEntity<>(jsonBody("text", text), headers),
                String.class
        );
    }

    private void registerDevice(String accessToken, String token) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> response = rest.postForEntity(
                "/api/v1/users/me/device-tokens",
                new HttpEntity<>(jsonBody(
                        "token", token,
                        "platform", "ANDROID",
                        "deviceId", "device-" + token
                ), headers),
                String.class
        );
        assertThat(response.getStatusCode().value())
                .as("POST device token: %s", response.getBody())
                .isEqualTo(200);
    }

    private void delete(String path, String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        ResponseEntity<String> response = rest.exchange(
                path,
                HttpMethod.DELETE,
                new HttpEntity<>(headers),
                String.class
        );
        assertThat(response.getStatusCode().value())
                .as("DELETE %s: %s", path, response.getBody())
                .isEqualTo(204);
    }

    private JsonNode post(String path, String accessToken, String body) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> response = rest.postForEntity(
                path,
                new HttpEntity<>(body, headers),
                String.class
        );
        assertThat(response.getStatusCode().value())
                .as("POST %s: %s", path, response.getBody())
                .isEqualTo(201);
        return objectMapper.readTree(response.getBody());
    }

    private void subscribe(StompSession session, UUID chatId, BlockingQueue<JsonNode> events) {
        session.subscribe("/topic/chats/" + chatId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return JsonNode.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                events.add((JsonNode) payload);
            }
        });
    }

    private JsonNode awaitEvent(BlockingQueue<JsonNode> events, String type)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (true) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                throw new AssertionError("Событие " + type + " не пришло за 10 секунд");
            }
            JsonNode event = events.poll(remaining, TimeUnit.NANOSECONDS);
            if (event == null) {
                throw new AssertionError("Событие " + type + " не пришло за 10 секунд");
            }
            if (type.equals(event.path("type").asText())) {
                return event;
            }
        }
    }

    private JsonNode getJson(String path, String accessToken) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        ResponseEntity<String> response = rest.exchange(
                path,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        assertThat(response.getStatusCode().value())
                .as("GET %s: %s", path, response.getBody())
                .isEqualTo(200);
        return objectMapper.readTree(response.getBody());
    }

    private void postNoContent(String path, String accessToken, String body) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> response = rest.postForEntity(
                path,
                new HttpEntity<>(body, headers),
                String.class
        );
        assertThat(response.getStatusCode().value())
                .as("POST %s: %s", path, response.getBody())
                .isEqualTo(204);
    }

    private StompSession connect(String accessToken) throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + accessToken);

        return stompClient
                .connectAsync(
                        "ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(),
                        connectHeaders,
                        new StompSessionHandlerAdapter() {
                            @Override
                            public void handleException(
                                    StompSession session,
                                    StompCommand command,
                                    StompHeaders headers,
                                    byte[] payload,
                                    Throwable exception
                            ) {
                                sessionError.compareAndSet(null, exception);
                            }

                            @Override
                            public void handleTransportError(
                                    StompSession session,
                                    Throwable exception
                            ) {
                                sessionError.compareAndSet(null, exception);
                            }
                        }
                )
                .get(15, TimeUnit.SECONDS);
    }

    private String jsonBody(Object... keyValues) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length; index += 2) {
            body.put((String) keyValues[index], keyValues[index + 1]);
        }
        return objectMapper.writeValueAsString(body);
    }

    private record Actor(String accessToken, UUID userId) {
    }
}
