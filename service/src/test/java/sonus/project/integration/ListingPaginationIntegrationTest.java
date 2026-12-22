package sonus.project.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.entity.ChatMember;
import sonus.project.entity.ChatRoom;
import sonus.project.entity.ChatType;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.ChatRoomRepository;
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
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ListingPaginationIntegrationTest {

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
    private ConcertRepository concertRepository;

    @Autowired
    private EmploymentRepository employmentRepository;

    @Autowired
    private ChatRoomRepository chatRoomRepository;

    @Autowired
    private ChatMemberRepository chatMemberRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User admin;
    private User employee;
    private String adminToken;
    private String employeeToken;

    @BeforeAll
    void setUpActors() {
        admin = seedUser("admin-paging@example.com", true);
        employee = seedUser("employee-paging@example.com", false);
        adminToken = token(admin);
        employeeToken = token(employee);
    }

    @Test
    void concertPagesKeepUpcomingFirstOrderWithoutDuplicates() throws Exception {
        Instant now = Instant.now();
        Concert nearA = seedConcert("near-a", now.plus(1, ChronoUnit.DAYS));
        Concert nearB = seedConcert("near-b", now.plus(1, ChronoUnit.DAYS));
        Concert far = seedConcert("far", now.plus(10, ChronoUnit.DAYS));
        Concert recent = seedConcert("recent", now.minus(1, ChronoUnit.DAYS));
        Concert old = seedConcert("old", now.minus(10, ChronoUnit.DAYS));

        List<UUID> nearIds = jdbcTemplate.queryForList(
                "select id from concerts where title in ('near-a', 'near-b') order by id asc",
                UUID.class
        );

        JsonNode first = json(get("/api/v1/admin/concerts?page=0&size=2", adminToken));
        assertThat(first.get("totalElements").asLong()).isEqualTo(5);
        assertThat(first.get("totalPages").asInt()).isEqualTo(3);
        assertThat(first.get("hasNext").asBoolean()).isTrue();
        assertThat(first.get("hasPrevious").asBoolean()).isFalse();
        assertThat(ids(first)).containsExactly(nearIds.get(0), nearIds.get(1));

        JsonNode second = json(get("/api/v1/admin/concerts?page=1&size=2", adminToken));
        assertThat(ids(second)).containsExactly(far.getId(), recent.getId());

        JsonNode third = json(get("/api/v1/admin/concerts?page=2&size=2", adminToken));
        assertThat(ids(third)).containsExactly(old.getId());
        assertThat(third.get("hasNext").asBoolean()).isFalse();
    }

    @Test
    void employeeConcertPagesIncludeOnlyActiveEmployments() throws Exception {
        Instant now = Instant.now();
        Concert near = seedConcert("my-near", now.plus(1, ChronoUnit.DAYS));
        Concert far = seedConcert("my-far", now.plus(10, ChronoUnit.DAYS));
        Concert past = seedConcert("my-past", now.minus(1, ChronoUnit.DAYS));

        assign(employee, near, ConcertRole.SCAN, EmploymentStatus.ACTIVE);
        assign(employee, near, ConcertRole.MERCH, EmploymentStatus.ACTIVE);
        assign(employee, far, ConcertRole.SCAN, EmploymentStatus.CANCELLED);
        assign(employee, past, ConcertRole.PHOTOGRAPHER, EmploymentStatus.ACTIVE);

        JsonNode page = json(get("/api/v1/concerts?page=0&size=2", employeeToken));

        assertThat(page.get("totalElements").asLong()).isEqualTo(2);
        assertThat(ids(page)).containsExactly(near.getId(), past.getId());
    }

    @Test
    void chatPagesUseUpdatedAtAndIdAsStableOrder() throws Exception {
        ChatRoom newest = seedChat("newest", employee);
        ChatRoom tieA = seedChat("tie-a", employee);
        ChatRoom tieB = seedChat("tie-b", employee);
        ChatRoom oldest = seedChat("oldest", employee);

        Instant base = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        setUpdatedAt(newest, base);
        setUpdatedAt(tieA, base.minus(1, ChronoUnit.HOURS));
        setUpdatedAt(tieB, base.minus(1, ChronoUnit.HOURS));
        setUpdatedAt(oldest, base.minus(2, ChronoUnit.HOURS));

        List<UUID> tieIds = jdbcTemplate.queryForList(
                "select id from chat_rooms where title in ('tie-a', 'tie-b') order by id desc",
                UUID.class
        );

        JsonNode first = json(get("/api/v1/chats?page=0&size=2", employeeToken));
        assertThat(first.get("totalElements").asLong()).isEqualTo(4);
        assertThat(first.get("totalPages").asInt()).isEqualTo(2);
        assertThat(ids(first)).containsExactly(newest.getId(), tieIds.get(0));

        JsonNode second = json(get("/api/v1/chats?page=1&size=2", employeeToken));
        assertThat(ids(second)).containsExactly(tieIds.get(1), oldest.getId());

        JsonNode adminPage = json(get("/api/v1/admin/chats?page=0&size=2", adminToken));
        assertThat(adminPage.get("totalElements").asLong()).isEqualTo(4);
        assertThat(ids(adminPage)).containsExactly(newest.getId(), tieIds.get(0));
    }

    private void setUpdatedAt(ChatRoom chat, Instant updatedAt) {
        jdbcTemplate.update(
                "update chat_rooms set updated_at = ? where id = ?",
                Timestamp.from(updatedAt),
                chat.getId()
        );
    }

    private User seedUser(String email, boolean admin) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName("Paging");
        user.setLastName("Test");
        user.setAdmin(admin);
        return userRepository.saveAndFlush(user);
    }

    private Concert seedConcert(String title, Instant startsAt) {
        Concert concert = new Concert();
        concert.setTitle(title);
        concert.setCity("Москва");
        concert.setVenue("Площадка");
        concert.setStartsAt(startsAt);
        concert.setStatus(ConcertStatus.PUBLISHED);
        concert.setCreatedBy(admin);
        return concertRepository.saveAndFlush(concert);
    }

    private void assign(User user, Concert concert, ConcertRole role, EmploymentStatus status) {
        Employment employment = new Employment();
        employment.setUser(user);
        employment.setConcert(concert);
        employment.setRole(role);
        employment.setStatus(status);
        employmentRepository.saveAndFlush(employment);
    }

    private ChatRoom seedChat(String title, User creator) {
        ChatRoom chat = new ChatRoom();
        chat.setType(ChatType.GROUP);
        chat.setTitle(title);
        chat.setCreatedBy(creator);
        ChatRoom saved = chatRoomRepository.saveAndFlush(chat);

        ChatMember member = new ChatMember();
        member.setChat(saved);
        member.setUser(creator);
        chatMemberRepository.saveAndFlush(member);
        return saved;
    }

    private String token(User user) {
        return jwtService.createAccessToken(user.getId()).value();
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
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
}
