package sonus.project.integration;

import sonus.project.support.EmbeddedPostgresDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SchemaMigrationIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
        registry.add("app.storage.root", () -> "target/test-storage");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayAppliesAllMigrationsSuccessfully() {
        List<Map<String, Object>> history = jdbcTemplate.queryForList(
                "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank"
        );

        assertThat(history).hasSize(14);
        assertThat(history)
                .extracting(row -> row.get("version"))
                .containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14");
        assertThat(history)
                .allSatisfy(row -> assertThat(row.get("success")).isEqualTo(true));
    }

    @Test
    void stageThreeIndexesExistInRealDatabase() {
        Integer doorsOpenIndex = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM pg_indexes WHERE indexname = 'ux_concert_timing_doors_open'",
                Integer.class
        );
        Integer timingTypeColumn = jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM information_schema.columns
                WHERE table_name = 'concert_timing' AND column_name = 'type'
                """,
                Integer.class
        );

        assertThat(doorsOpenIndex).isEqualTo(1);
        assertThat(timingTypeColumn).isEqualTo(1);
    }

    @Test
    void ticketUniquenessIsScopedToConcert() {
        List<String> uniqueConstraints = jdbcTemplate.queryForList(
                """
                SELECT conname
                FROM pg_constraint
                WHERE conrelid = 'tickets'::regclass
                  AND contype = 'u'
                ORDER BY conname
                """,
                String.class
        );

        assertThat(uniqueConstraints).containsExactly(
                "ux_tickets_concert_number",
                "ux_tickets_concert_qr_code"
        );
    }

    @Test
    void merchIdempotencyColumnsAndIndexExist() {
        Integer columns = jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM information_schema.columns
                WHERE table_name = 'merch_operations'
                  AND column_name IN ('idempotency_key', 'request_hash')
                """,
                Integer.class
        );
        Integer index = jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM pg_indexes
                WHERE indexname = 'ux_merch_operations_concert_idempotency'
                """,
                Integer.class
        );

        assertThat(columns).isEqualTo(2);
        assertThat(index).isEqualTo(1);
    }

    @Test
    void refreshTokenCleanupIndexExists() {
        Integer index = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM pg_indexes WHERE indexname = 'ix_refresh_tokens_expires'",
                Integer.class
        );

        assertThat(index).isEqualTo(1);
    }

    @Test
    void concertDocumentsTableAndConstraintsExist() {
        List<String> constraints = jdbcTemplate.queryForList(
                """
                SELECT conname
                FROM pg_constraint
                WHERE conrelid = 'concert_documents'::regclass
                  AND contype = 'c'
                ORDER BY conname
                """,
                String.class
        );
        Integer index = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM pg_indexes WHERE indexname = 'ix_concert_documents_concert'",
                Integer.class
        );

        assertThat(constraints).contains(
                "ck_concert_documents_kind",
                "ck_concert_documents_file_fields",
                "ck_concert_documents_size"
        );
        assertThat(index).isEqualTo(1);
    }

    @Test
    void pinnedConcertInfoColumnsExist() {
        List<String> columns = jdbcTemplate.queryForList(
                """
                SELECT column_name
                FROM information_schema.columns
                WHERE table_name = 'concerts'
                  AND column_name IN ('pinned_text', 'contacts')
                ORDER BY column_name
                """,
                String.class
        );

        assertThat(columns).containsExactly("contacts", "pinned_text");
    }

    @Test
    void hibernateSchemaValidationCoversAllEntities() {
                        List<String> tables = jdbcTemplate.queryForList(
                """
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                ORDER BY table_name
                """,
                String.class
        );

        assertThat(tables).contains(
                "users",
                "concerts",
                "employments",
                "tickets",
                "access_lists",
                "concert_timing",
                "concert_documents",
                "chat_rooms",
                "chat_members",
                "messages",
                "message_attachments",
                "guides",
                "riders",
                "rider_items"
        );
    }

    @Test
    void roleGuidesAreSeeded() {
        List<String> roles = jdbcTemplate.queryForList(
                "SELECT role FROM guides ORDER BY role",
                String.class
        );

        assertThat(roles).containsExactly(
                "CONCERT_ADMIN",
                "MANAGER",
                "MERCH",
                "PHOTOGRAPHER",
                "SCAN"
        );
    }
}
