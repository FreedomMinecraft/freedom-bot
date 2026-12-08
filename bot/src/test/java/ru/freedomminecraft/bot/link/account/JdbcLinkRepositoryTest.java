package ru.freedomminecraft.bot.link.account;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class JdbcLinkRepositoryTest extends LinkRepositoryContractTest {
    private Connection connection;

    @Override
    protected LinkRepository createRepository() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        return new JdbcLinkRepository(connection);
    }

    @AfterEach
    void closeConnection() throws SQLException {
        connection.close();
    }

    @Test
    void linksSurviveReopening(@TempDir Path directory) throws SQLException {
        String url = "jdbc:sqlite:" + directory.resolve("bot.db");
        AccountLink link = new AccountLink(1L,
            UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7"), "Steve",
            Instant.parse("2026-12-07T18:00:00Z"));

        try (Connection first = DriverManager.getConnection(url)) {
            new JdbcLinkRepository(first).save(link);
        }

        try (Connection second = DriverManager.getConnection(url)) {
            assertEquals(link, new JdbcLinkRepository(second).findByUser(1L).orElseThrow());
        }
    }
}
