package ru.freedomminecraft.bot.twofactor;

import java.sql.DriverManager;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.login.status.LoginStatus;

import static org.junit.jupiter.api.Assertions.*;

class JdbcLoginAttemptRepositoryTest {
    private final UUID player = UUID.randomUUID();

    private LoginAttempt attempt(UUID id, long user) {
        return new LoginAttempt(UUID.randomUUID(), id, user, "127.0.0.1",
            Instant.parse("2026-12-15T10:00:00Z"), LoginStatus.PENDING);
    }

    @Test
    void savesAndUpdatesStatus() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            var repo = new JdbcLoginAttemptRepository(db);
            var first = attempt(player, 1);

            repo.save(first);
            assertEquals(first, repo.findByPlayer(player).orElseThrow());

            var confirmed = first.withStatus(LoginStatus.CONFIRMED);
            repo.save(confirmed);

            assertEquals(confirmed,
                repo.findByRequest(first.requestId()).orElseThrow());
        }
    }

    @Test
    void newRequestReplacesOldOne() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            var repo = new JdbcLoginAttemptRepository(db);

            var first = attempt(player, 1);
            var next = attempt(player, 1);

            repo.save(first);
            repo.save(next);

            assertTrue(repo.findByRequest(first.requestId()).isEmpty());
            assertEquals(next, repo.findByPlayer(player).orElseThrow());
        }
    }

    @Test
    void deletionResetsOrderOnlyForSelectedUser() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            var repo = new JdbcLoginAttemptRepository(db);
            var other = attempt(UUID.randomUUID(), 2);

            repo.save(attempt(player, 1));
            repo.save(other);

            assertTrue(repo.acceptOrder(player, 1, 5));
            assertTrue(repo.acceptOrder(other.playerId(), 2, 5));

            repo.deleteByUser(1);

            assertTrue(repo.findByPlayer(player).isEmpty());
            assertTrue(repo.acceptOrder(player, 1, 1));

            assertEquals(other,
                repo.findByPlayer(other.playerId()).orElseThrow());

            assertFalse(repo.acceptOrder(other.playerId(), 2, 1));
        }
    }
}
