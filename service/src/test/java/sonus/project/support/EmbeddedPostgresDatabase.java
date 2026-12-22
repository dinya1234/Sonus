package sonus.project.support;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

public final class EmbeddedPostgresDatabase {

    private static final String USERNAME = "postgres";
    private static final String PASSWORD = "postgres";

    private static EmbeddedPostgres server = startServer();

    private final String name;
    private final String jdbcUrl;

    private EmbeddedPostgresDatabase(String name) {
        this.name = name;
        this.jdbcUrl = "jdbc:postgresql://localhost:" + server.getPort() + "/" + name;
    }

    public static EmbeddedPostgresDatabase create() {
        String name = "sonus_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = server.getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Не удалось создать тестовую базу данных " + name,
                    exception
            );
        }
        return new EmbeddedPostgresDatabase(name);
    }

    public void register(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> jdbcUrl);
        registry.add("spring.datasource.username", () -> USERNAME);
        registry.add("spring.datasource.password", () -> PASSWORD);
    }

    public String jdbcUrl() {
        return jdbcUrl;
    }

    public String name() {
        return name;
    }

    private static synchronized EmbeddedPostgres startServer() {
        if (server != null) {
            return server;
        }
        try {
            EmbeddedPostgres started = EmbeddedPostgres.builder().start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    started.close();
                } catch (IOException ignored) {
                                    }
            }, "embedded-postgres-shutdown"));
            return started;
        } catch (IOException exception) {
            throw new UncheckedIOException("Не удалось запустить встроенный PostgreSQL", exception);
        }
    }
}
