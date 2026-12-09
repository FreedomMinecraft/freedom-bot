package ru.freedomminecraft.bot.link.code;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Optional;

import ru.freedomminecraft.bot.storage.StorageException;

public class JdbcLinkCodeRepository implements LinkCodeRepository{
    private final Connection connection;

    public JdbcLinkCodeRepository(Connection connection) {
        this.connection = connection;
        createTableIfMissing();
    }

    private void createTableIfMissing() {
        String sql = """
            CREATE TABLE IF NOT EXISTS link_codes (
                user_id    BIGINT PRIMARY KEY,
                code       TEXT   NOT NULL UNIQUE,
                expires_at TEXT   NOT NULL
            )
            """;
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new StorageException("Не удалось создать таблицу кодов привязки", e);
        }
    }

    @Override
    public synchronized void save(PendingCode pending) {
        // убираем старый код этого пользователя и чужую запись с тем же кодом (истёкшую)
        String delete = "DELETE FROM link_codes WHERE user_id = ? OR code = ?";
        String insert = "INSERT INTO link_codes (user_id, code, expires_at) VALUES (?, ?, ?)";
        try (PreparedStatement deleteOld = connection.prepareStatement(delete);
             PreparedStatement insertNew = connection.prepareStatement(insert)) {
            deleteOld.setLong(1, pending.userId());
            deleteOld.setString(2, pending.code().value());
            deleteOld.executeUpdate();

            insertNew.setLong(1, pending.userId());
            insertNew.setString(2, pending.code().value());
            insertNew.setString(3, pending.expiresAt().toString());
            insertNew.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Не удалось сохранить код пользователя " + pending.userId(), e);
        }
    }

    @Override
    public synchronized Optional<PendingCode> findByCode(LinkCode code) {
        String sql = "SELECT * FROM link_codes WHERE code = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, code.value());
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new PendingCode(
                    new LinkCode(rows.getString("code")),
                    rows.getLong("user_id"),
                    Instant.parse(rows.getString("expires_at"))));
            }
        } catch (SQLException e) {
            throw new StorageException("Не удалось прочитать код привязки", e);
        }
    }

    @Override
    public synchronized boolean deleteByUser(long userId) {
        String sql = "DELETE FROM link_codes WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new StorageException("Не удалось удалить код пользователя " + userId, e);
        }
    }
}
