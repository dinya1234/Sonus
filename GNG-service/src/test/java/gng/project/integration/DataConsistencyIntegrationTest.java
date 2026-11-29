package gng.project.integration;

import gng.project.entity.AccessListEntry;
import gng.project.entity.ChatRoom;
import gng.project.entity.ChatType;
import gng.project.entity.Concert;
import gng.project.entity.ConcertDocument;
import gng.project.entity.ConcertDocumentKind;
import gng.project.entity.ConcertStatus;
import gng.project.entity.Ticket;
import gng.project.entity.User;
import gng.project.repository.AccessListEntryRepository;
import gng.project.repository.ChatRoomRepository;
import gng.project.repository.ConcertDocumentRepository;
import gng.project.repository.ConcertRepository;
import gng.project.repository.EmploymentRepository;
import gng.project.repository.RiderRepository;
import gng.project.repository.TicketRepository;
import gng.project.repository.UserRepository;
import gng.project.repository.UsageStats;
import gng.project.support.EmbeddedPostgresDatabase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DataConsistencyIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
    }

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ConcertRepository concertRepository;

    @Autowired
    private ConcertDocumentRepository documentRepository;

    @Autowired
    private ChatRoomRepository chatRoomRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private AccessListEntryRepository accessListEntryRepository;

    @Autowired
    private EmploymentRepository employmentRepository;

    @Autowired
    private RiderRepository riderRepository;

    private UUID userId;
    private UUID concertId;
    private UUID documentId;
    private UUID chatId;

    @BeforeAll
    void seedData() {
        User user = new User();
        user.setEmail("data-consistency@example.com");
        user.setPasswordHash("not-used-in-this-test");
        user.setFirstName("Data");
        user.setLastName("Consistency");
        userId = userRepository.saveAndFlush(user).getId();

        Concert concert = new Concert();
        concert.setTitle("Концерт для проверки блокировок");
        concert.setCity("Москва");
        concert.setVenue("Зал");
        concert.setStartsAt(Instant.now().plusSeconds(86_400));
        concert.setStatus(ConcertStatus.PUBLISHED);
        concert.setCreatedBy(user);
        concertId = concertRepository.saveAndFlush(concert).getId();

        for (int i = 1; i <= 3; i++) {
            Ticket ticket = new Ticket();
            ticket.setConcert(concert);
            ticket.setNumber("T-" + i);
            ticket.setQrCode("QR-" + i);
            ticket.setUsed(i <= 2);
            ticket.setUsedAt(ticket.isUsed() ? Instant.now() : null);
            ticketRepository.saveAndFlush(ticket);
        }

        for (int i = 1; i <= 2; i++) {
            AccessListEntry entry = new AccessListEntry();
            entry.setConcert(concert);
            entry.setCreatedBy(user);
            entry.setFullName("Гость " + i);
            entry.setUsed(i == 1);
            accessListEntryRepository.saveAndFlush(entry);
        }

        ConcertDocument document = new ConcertDocument();
        document.setConcert(concert);
        document.setCreatedBy(user);
        document.setKind(ConcertDocumentKind.TABLE);
        document.setTitle("Таблица");
        document.setContent("a,b,c");
        document.setSortOrder(0);
        documentId = documentRepository.saveAndFlush(document).getId();

        ChatRoom chat = new ChatRoom();
        chat.setType(ChatType.GROUP);
        chat.setTitle("Чат для проверки блокировок");
        chat.setCreatedBy(user);
        chatId = chatRoomRepository.saveAndFlush(chat).getId();
    }

    @Test
    @Transactional
    void usageStatsReturnBothCountersConsistently() {
        UsageStats tickets = ticketRepository.usageByConcertId(concertId);
        UsageStats accessList = accessListEntryRepository.usageByConcertId(concertId);

        assertThat(tickets.total()).isEqualTo(3);
        assertThat(tickets.used()).isEqualTo(2);
        assertThat(accessList.total()).isEqualTo(2);
        assertThat(accessList.used()).isEqualTo(1);
    }

    @Test
    @Transactional
    void locksAreExecutableOnPostgres() {
        assertThat(documentRepository.lockDocuments("test-concert-docs:" + concertId)).isEqualTo(1);
        assertThat(riderRepository.lockCreation("test-rider-create:" + concertId)).isEqualTo(1);
        assertThat(employmentRepository.lockAssignment("test-employment:" + concertId)).isEqualTo(1);

        assertThat(concertRepository.findForUpdate(concertId)).isPresent();
        assertThat(userRepository.findForUpdate(userId)).isPresent();
        assertThat(chatRoomRepository.findForUpdate(chatId)).isPresent();
        assertThat(documentRepository.findForUpdateByIdAndConcertId(documentId, concertId)).isPresent();
    }
}
