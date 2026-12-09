package ru.freedomminecraft.bot.privacy;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class JdbcConsentRepositoryTest extends ConsentRepositoryContractTest {
    private Connection connection;

    @Override
    protected ConsentRepository createRepository() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        return new JdbcConsentRepository(connection);
    }

    @AfterEach
    void closeConnection() throws SQLException {
        connection.close();
    }

    @Test
    void consentSurvivesReopening(@TempDir Path directory) throws SQLException {
        String url = "jdbc:sqlite:" + directory.resolve("bot.db");

        try (Connection first = DriverManager.getConnection(url)) {
            new JdbcConsentRepository(first).give(1L, Instant.parse("2026-12-08T10:00:00Z"));
        }

        try (Connection second = DriverManager.getConnection(url)) {
            assertTrue(new JdbcConsentRepository(second).hasConsent(1L));
        }
    }
}
