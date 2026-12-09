package ru.freedomminecraft.bot.link.code;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class JdbcLinkCodeRepositoryTest extends LinkCodeRepositoryContractTest {
    private Connection connection;

    @Override
    protected LinkCodeRepository createRepository() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        return new JdbcLinkCodeRepository(connection);
    }

    @AfterEach
    void closeConnection() throws SQLException {
        connection.close();
    }

    @Test
    void codesSurviveReopening(@TempDir Path directory) throws SQLException {
        String url = "jdbc:sqlite:" + directory.resolve("bot.db");
        PendingCode pending = new PendingCode(new LinkCode("K7M2QX"), 1L,
            Instant.parse("2026-12-07T18:10:00Z"));

        try (Connection first = DriverManager.getConnection(url)) {
            new JdbcLinkCodeRepository(first).save(pending);
        }

        try (Connection second = DriverManager.getConnection(url)) {
            assertEquals(pending,
                new JdbcLinkCodeRepository(second).findByCode(pending.code()).orElseThrow());
        }
    }
}
