package ru.freedomminecraft.bot.guide;

import java.io.IOException;
import java.sql.*;
import java.util.HashMap;
import java.util.Objects;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import ru.freedomminecraft.bot.storage.StorageException;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;

public class JdbcGuideRepository implements GuideRepository {
    private final Connection connection;
    private final ObjectMapper json = new ObjectMapper();

    public JdbcGuideRepository(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
        createTablesIfMissing();
    }

    private void createTablesIfMissing() {
        try (Statement sql = connection.createStatement()) {
            sql.executeUpdate("""
                CREATE TABLE IF NOT EXISTS guide_snapshots (
                    kind TEXT PRIMARY KEY, revision INTEGER NOT NULL, payload TEXT NOT NULL
                )
                """);
            sql.executeUpdate("""
                CREATE TABLE IF NOT EXISTS guide_descriptions (
                    clan_uuid TEXT PRIMARY KEY, description TEXT NOT NULL
                )
                """);
        } catch (SQLException e) {
            throw new StorageException("Не удалось создать таблицы путеводителя", e);
        }
    }

    @Override
    public synchronized void saveRaces(RaceSnapshotRequest request) {
        write("races", request.revision(), request);
    }

    @Override
    public synchronized void saveClans(ClanSnapshotRequest request) {
        write("clans", request.revision(), request);
    }

    private void write(String kind, long revision, Object data) {
        String sql = """
            INSERT INTO guide_snapshots(kind, revision, payload) VALUES (?, ?, ?)
            ON CONFLICT(kind) DO UPDATE SET
                revision = excluded.revision, payload = excluded.payload
            WHERE excluded.revision > guide_snapshots.revision
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, kind);
            statement.setLong(2, revision);
            statement.setString(3, json.writeValueAsString(data));
            statement.executeUpdate();
        } catch (SQLException | IOException e) {
            throw new StorageException("Не удалось сохранить снимок " + kind, e);
        }
    }

    @Override
    public synchronized Optional<RaceSnapshotRequest> findRaces() {
        return read("races", RaceSnapshotRequest.class);
    }

    @Override
    public synchronized Optional<ClanSnapshotRequest> findClans() {
        return read("clans", ClanSnapshotRequest.class);
    }

    private <T> Optional<T> read(String kind, Class<T> type) {
        String sql = "SELECT payload FROM guide_snapshots WHERE kind = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, kind);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(json.readValue(rows.getString(1), type));
            }
        } catch (SQLException | IOException e) {
            throw new StorageException("Не удалось прочитать снимок " + kind, e);
        }
    }

    @Override
    public synchronized Map<UUID, String> findDescriptions() {
        Map<UUID, String> result = new HashMap<>();
        String sql = "SELECT clan_uuid, description FROM guide_descriptions";
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                result.put(UUID.fromString(rows.getString(1)), rows.getString(2));
            }
            return Map.copyOf(result);
        } catch (SQLException | IllegalArgumentException e) {
            throw new StorageException("Не удалось прочитать описания кланов", e);
        }
    }

    @Override
    public synchronized void saveDescription(UUID clanId, String text){
        String sql = """
            INSERT INTO guide_descriptions(clan_uuid, description) VALUES (?, ?)
            ON CONFLICT(clan_uuid) DO UPDATE SET description = excluded.description
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, clanId.toString());
            statement.setString(2, text);
            statement.executeUpdate();
        } catch (SQLException e){
            throw new StorageException("Не удалось сохранить описание клана", e);
        }
    }
}
