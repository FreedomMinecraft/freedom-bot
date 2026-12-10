package ru.freedomminecraft.bot.twofactor;

import java.sql.*;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import ru.freedomminecraft.bot.storage.StorageException;
import ru.freedomminecraft.common.api.login.status.LoginStatus;

public class JdbcLoginAttemptRepository implements LoginAttemptRepository {
    private final Connection connection;

    public JdbcLoginAttemptRepository(Connection connection){
        this.connection = connection;
        String sql = """
            CREATE TABLE IF NOT EXISTS login_attempts (
                player_id TEXT PRIMARY KEY,
                request_id TEXT NOT NULL UNIQUE,
                user_id BIGINT NOT NULL,
                ip TEXT NOT NULL,
                created_at TEXT NOT NULL,
                status TEXT NOT NULL
            )
            """;
        try (Statement statement = connection.createStatement()){
            statement.execute(sql);
        } catch (SQLException e){
            throw new StorageException("Не удалось создать таблицу входов", e);
        }
    }

    @Override
    public synchronized void save(LoginAttempt a){
        String sql = """
            INSERT INTO login_attempts
                (player_id, request_id, user_id, ip, created_at, status)
               VALUES (?, ?, ?, ?, ?, ?)
               ON CONFLICT(player_id) DO UPDATE SET
                   request_id = excluded.request_id,
                   user_id = excluded.user_id,
                   ip = excluded.ip,
                   created_at = excluded.created_at,
                   status = excluded.status
               """;
        try (PreparedStatement s = connection.prepareStatement(sql)){
            s.setString(1, a.playerId().toString());
            s.setString(2, a.requestId().toString());
            s.setLong(3, a.userId());
            s.setString(4, a.ip());
            s.setString(5, a.createdAt().toString());
            s.setString(6, a.status().name());
            s.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Не удалось сохранить запрос входа", e);
        }
    }

    private LoginAttempt read(ResultSet row) throws SQLException {
        return new LoginAttempt(
            UUID.fromString(row.getString("request_id")),
            UUID.fromString(row.getString("player_id")),
            row.getLong("user_id"),
            row.getString("ip"),
            Instant.parse(row.getString("created_at")),
            LoginStatus.valueOf(row.getString("status")));
    }

    @Override
    public synchronized Optional<LoginAttempt> findByPlayer(UUID playerId){
        return find("SELECT * FROM login_attempts WHERE player_id = ?", playerId);
    }

    @Override
    public synchronized Optional<LoginAttempt> findByRequest(UUID requestId){
        return find("SELECT * FROM login_attempts WHERE request_id = ?", requestId);
    }

    private Optional<LoginAttempt> find (String sql, UUID id){
        try (PreparedStatement s = connection.prepareStatement(sql)){
            s.setString(1, id.toString());
            try (ResultSet rows = s.executeQuery()){
                return rows.next() ? Optional.of(read(rows)) : Optional.empty();
            }
        } catch (SQLException e){
            throw new StorageException("Не удалось прочитать запрос входа", e);
        }
    }

    @Override
    public synchronized void deleteByUser(long userId){
        try (PreparedStatement s = connection.prepareStatement(
            "DELETE FROM login_attempts WHERE user_id = ?")){
            s.setLong(1, userId);
            s.executeUpdate();
        } catch (SQLException e){
            throw new StorageException("Не удалось удалить запросы входа", e);
        }
    }
}
