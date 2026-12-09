package ru.freedomminecraft.bot.twofactor;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class JdbcTrustedIpRepositoryTest extends TrustedIpRepositoryContractTest {
    private Connection connection;

    @Override
    protected TrustedIpRepository createRepository() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        return new JdbcTrustedIpRepository(connection);
    }

    @AfterEach
    void closeConnection() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    void trustSurvivesReopening(@TempDir Path directory) throws SQLException {
        String url = "jdbc:sqlite:" + directory.resolve("bot.db");
        UUID playerId = UUID.randomUUID();
        String ip = "192.0.2.10";

        try (Connection first = DriverManager.getConnection(url)) {
            new JdbcTrustedIpRepository(first).remember(1L, playerId, ip);
        }

        try (Connection second = DriverManager.getConnection(url)) {
            TrustedIpRepository repository = new JdbcTrustedIpRepository(second);
            assertTrue(repository.isTrusted(1L, playerId, ip));
            assertEquals(List.of(ip), repository.findByUser(1L));
            repository.deleteByUser(1L);
        }

        try (Connection third = DriverManager.getConnection(url)) {
            assertTrue(new JdbcTrustedIpRepository(third).findByUser(1L).isEmpty());
        }
    }
}
