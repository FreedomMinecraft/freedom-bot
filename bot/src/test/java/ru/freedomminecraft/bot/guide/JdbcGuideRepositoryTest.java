package ru.freedomminecraft.bot.guide;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class JdbcGuideRepositoryTest extends GuideRepositoryContractTest {
    private Connection connection;

    @Override
    protected GuideRepository createRepository() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        return new JdbcGuideRepository(connection);
    }

    @AfterEach
    void closeConnection() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    void preservesLeaderAndDescriptionAfterRestart(@TempDir Path directory) throws SQLException {
        String url = "jdbc:sqlite:" + directory.resolve("bot.db");
        String id = UUID.randomUUID().toString();
        String leader = UUID.randomUUID().toString();
        var clan = new ClanInfo(id, "FOX", leader, "Alex", List.of("Max"), 4);
        var renamed = new ClanInfo(id, "CAT", leader, "Alex", List.of("Max"), 4);
        try (Connection first = DriverManager.getConnection(url)) {
            var repository = new JdbcGuideRepository(first);
            repository.saveClans(new ClanSnapshotRequest(1, List.of(clan)));
            try (var sql = first.prepareStatement(
                "INSERT INTO guide_descriptions(clan_uuid, description) VALUES (?, ?)")) {
                sql.setString(1, id);
                sql.setString(2, "Наш клан");
                sql.executeUpdate();
            }
            repository.saveClans(new ClanSnapshotRequest(2, List.of(renamed)));
        }
        try (Connection second = DriverManager.getConnection(url)) {
            var repository = new JdbcGuideRepository(second);
            repository.saveClans(new ClanSnapshotRequest(1, List.of()));
            assertEquals(renamed, repository.findClans().orElseThrow().clans().getFirst());
            var card = new GuideSync(repository).clans().load().orElseThrow().clans().getFirst();
            assertEquals("Наш клан", card.description());
            assertEquals("CAT", card.name());
        }
    }
}
