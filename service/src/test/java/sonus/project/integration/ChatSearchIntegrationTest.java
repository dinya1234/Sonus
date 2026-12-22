package sonus.project.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.entity.ChatMember;
import sonus.project.entity.ChatRoom;
import sonus.project.entity.ChatType;
import sonus.project.entity.Message;
import sonus.project.entity.User;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.ChatRoomRepository;
import sonus.project.repository.MessageRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatSearchIntegrationTest {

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
    private ChatRoomRepository chatRoomRepository;

    @Autowired
    private ChatMemberRepository chatMemberRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User admin;
    private User alice;
    private User bob;
    private String adminToken;
    private String aliceToken;
    private String bobToken;

    @BeforeAll
    void setUpActors() {
        admin = seedUser("admin-chat-search@example.com", "System", "Admin", true);
        alice = seedUser("alice-chat-search@example.com", "Alice", "Smith", false);
        bob = seedUser("bob-chat-search@example.com", "Bob", "Jones", false);
        adminToken = token(admin);
        aliceToken = token(alice);
        bobToken = token(bob);
    }

    @Test
    void chatSearchMatchesTitleDescriptionAndParticipantsOnlyForAccessibleChats() throws Exception {
        ChatRoom titleMatch = seedChat(
                "VenueAlpha",
                "no description",
                alice,
                alice
        );
        ChatRoom participantMatch = seedChat(
                "ServiceChat",
                "planned maintenance",
                alice,
                alice,
                bob
        );
        seedChat("SecretChat", "hidden", bob, bob);

        JsonNode byTitle = json(get("/api/v1/chats/search?query=venuealpha", aliceToken));
        assertThat(ids(byTitle)).containsExactly(titleMatch.getId());

        JsonNode byDescription = json(get("/api/v1/chats/search?query=maintenance", aliceToken));
        assertThat(ids(byDescription)).containsExactly(participantMatch.getId());

        JsonNode byParticipant = json(get("/api/v1/chats/search?query=bob", aliceToken));
        assertThat(ids(byParticipant)).containsExactly(participantMatch.getId());

        JsonNode bobSearch = json(get("/api/v1/chats/search?query=secret", bobToken));
        assertThat(ids(bobSearch)).hasSize(1);

        JsonNode aliceSecret = json(get("/api/v1/chats/search?query=secret", aliceToken));
        assertThat(ids(aliceSecret)).isEmpty();

        JsonNode adminSearch = json(get("/api/v1/admin/chats/search?query=secret", adminToken));
        assertThat(ids(adminSearch)).hasSize(1);
    }

    @Test
    void messageSearchIsScopedToMembershipAndAllowsAdminToSearchAnyChat() throws Exception {
        ChatRoom aliceChat = seedChat("AliceReportChat", "reports", alice, alice);
        ChatRoom sharedChat = seedChat("SharedReportChat", "reports", alice, alice, bob);
        ChatRoom bobChat = seedChat("BobReportChat", "reports", bob, bob);

        Message old = seedMessage(aliceChat, alice, "ReportToken from Alice");
        Message newest = seedMessage(sharedChat, bob, "ReportToken from shared chat");
        Message foreign = seedMessage(bobChat, bob, "ReportToken from Bob");
        setCreatedAt(old, Instant.now().minus(2, ChronoUnit.HOURS));
        setCreatedAt(newest, Instant.now().minus(1, ChronoUnit.HOURS));
        setCreatedAt(foreign, Instant.now());

        JsonNode alicePage = json(get("/api/v1/chats/messages/search?query=reporttoken", aliceToken));
        assertThat(messageIds(alicePage)).containsExactly(newest.getId(), old.getId());
        assertThat(messageChatIds(alicePage))
                .doesNotContain(bobChat.getId())
                .containsExactlyInAnyOrder(sharedChat.getId(), aliceChat.getId());

        ResponseEntity<String> forbidden = get(
                "/api/v1/chats/messages/search?query=reporttoken&chatId=" + bobChat.getId(),
                aliceToken
        );
        assertThat(forbidden.getStatusCode().value()).isEqualTo(403);
        assertThat(objectMapper.readTree(forbidden.getBody()).get("code").asText())
                .isEqualTo("NOT_CHAT_MEMBER");

        JsonNode adminPage = json(get(
                "/api/v1/admin/chats/messages/search?query=reporttoken&size=2",
                adminToken
        ));
        assertThat(adminPage.get("totalElements").asLong()).isEqualTo(3);
        assertThat(adminPage.get("totalPages").asInt()).isEqualTo(2);
        assertThat(adminPage.get("hasNext").asBoolean()).isTrue();
        assertThat(messageIds(adminPage)).containsExactly(foreign.getId(), newest.getId());

        JsonNode inChat = json(get(
                "/api/v1/admin/chats/messages/search?query=reporttoken&chatId=" + bobChat.getId(),
                adminToken
        ));
        assertThat(messageChatIds(inChat)).containsExactly(bobChat.getId());
    }

    @Test
    void searchEscapesLikeWildcards() throws Exception {
        ChatRoom chat = seedChat("PercentChat", "percent", alice, alice);
        Message literal = seedMessage(chat, alice, "100% discount");
        seedMessage(chat, alice, "100 percent discount");

        JsonNode page = json(get("/api/v1/chats/messages/search?query=100%25", aliceToken));

        assertThat(messageIds(page)).containsExactly(literal.getId());
    }

    private User seedUser(String email, String firstName, String lastName, boolean admin) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setAdmin(admin);
        return userRepository.saveAndFlush(user);
    }

    private ChatRoom seedChat(String title, String description, User creator, User... members) {
        ChatRoom chat = new ChatRoom();
        chat.setType(ChatType.GROUP);
        chat.setTitle(title);
        chat.setDescription(description);
        chat.setCreatedBy(creator);
        ChatRoom saved = chatRoomRepository.saveAndFlush(chat);
        Arrays.stream(members).distinct().forEach(member -> {
            ChatMember membership = new ChatMember();
            membership.setChat(saved);
            membership.setUser(member);
            chatMemberRepository.saveAndFlush(membership);
        });
        return saved;
    }

    private Message seedMessage(ChatRoom chat, User sender, String text) {
        Message message = new Message();
        message.setChat(chat);
        message.setSender(sender);
        message.setText(text);
        return messageRepository.saveAndFlush(message);
    }

    private void setCreatedAt(Message message, Instant createdAt) {
        jdbcTemplate.update(
                "update messages set created_at = ?, updated_at = ? where id = ?",
                Timestamp.from(createdAt),
                Timestamp.from(createdAt),
                message.getId()
        );
    }

    private String token(User user) {
        return jwtService.createAccessToken(user.getId()).value();
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(URI.create(path), HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    private JsonNode json(ResponseEntity<String> response) throws Exception {
        assertThat(response.getStatusCode().value())
                .as("ответ: %s", response.getBody())
                .isEqualTo(200);
        return objectMapper.readTree(response.getBody());
    }

    private List<UUID> ids(JsonNode page) {
        List<UUID> result = new ArrayList<>();
        page.get("items").forEach(item -> result.add(UUID.fromString(item.get("id").asText())));
        return result;
    }

    private List<UUID> messageIds(JsonNode page) {
        List<UUID> result = new ArrayList<>();
        page.get("items").forEach(item -> result.add(UUID.fromString(item.get("id").asText())));
        return result;
    }

    private List<UUID> messageChatIds(JsonNode page) {
        List<UUID> result = new ArrayList<>();
        page.get("items").forEach(item -> result.add(UUID.fromString(item.get("chatId").asText())));
        return result;
    }
}
