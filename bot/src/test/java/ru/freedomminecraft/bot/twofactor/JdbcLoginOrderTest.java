package ru.freedomminecraft.bot.twofactor;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class JdbcLoginOrderTest {
    @Test
    void remembersOrderAfterReopenAndClearsItOnUnlink(@TempDir Path directory) throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("login.db");
        UUID player = UUID.randomUUID();
        try (var db = DriverManager.getConnection(url)) {
            var attempts = new JdbcLoginAttemptRepository(db);
            assertTrue(attempts.acceptOrder(player, 200, 30));
        }
        try (var db = DriverManager.getConnection(url)) {
            var attempts = new JdbcLoginAttemptRepository(db);
            assertFalse(attempts.acceptOrder(player, 200, 29));
            assertFalse(attempts.acceptOrder(player, 200, 30));
            assertTrue(attempts.acceptOrder(player, 200, 31));
            attempts.deleteByUser(200);
            assertTrue(attempts.acceptOrder(player, 201, 1));
        }
    }
}
