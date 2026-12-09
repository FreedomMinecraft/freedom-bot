package ru.freedomminecraft.bot.link.account;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ru.freedomminecraft.bot.storage.StorageException;

public class JdbcLinkRepository implements LinkRepository{
    private final Connection connection;

    public JdbcLinkRepository(Connection connection) {
        this.connection = connection;
        createTableIfMissing();
    }

    private void createTableIfMissing() {
        String sql = """
            CREATE TABLE IF NOT EXISTS account_links (
                user_id   BIGINT PRIMARY KEY,
                player_id TEXT   NOT NULL UNIQUE,
                nick      TEXT   NOT NULL,
                linked_at TEXT   NOT NULL
            )
            """;
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new StorageException("Не удалось создать таблицу привязок", e);
        }
    }

    @Override
    public synchronized void save(AccountLink link) {
        if (findByUser(link.userId()).isPresent()) {
            throw new IllegalStateException("Пользователь " + link.userId() + " уже привязан");
        }
        if (findByPlayer(link.playerId()).isPresent()) {
            throw new IllegalStateException("Игрок " + link.playerId() + " уже привязан");
        }
        String sql = "INSERT INTO account_links (user_id, player_id, nick, linked_at) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, link.userId());
            statement.setString(2, link.playerId().toString());
            statement.setString(3, link.nick());
            statement.setString(4, link.linkedAt().toString());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Не удалось сохранить привязку пользователя " + link.userId(), e);
        }
    }

    @Override
    public synchronized Optional<AccountLink> findByUser(long userId) {
        String sql = "SELECT * FROM account_links WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            return readOne(statement);
        } catch (SQLException e) {
            throw new StorageException("Не удалось прочитать привязку пользователя " + userId, e);
        }
    }

    @Override
    public synchronized Optional<AccountLink> findByPlayer(UUID playerId) {
        String sql = "SELECT * FROM account_links WHERE player_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            return readOne(statement);
        } catch (SQLException e) {
            throw new StorageException("Не удалось прочитать привязку игрока " + playerId, e);
        }
    }

    @Override
    public synchronized boolean unlink(long userId) {
        String sql = "DELETE FROM account_links WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new StorageException("Не удалось отвязать пользователя " + userId, e);
        }
    }

    /** Строка результата -> AccountLink; пустой результат -> Optional.empty() */
    private static Optional<AccountLink> readOne(PreparedStatement statement) throws SQLException {
        try (ResultSet rows = statement.executeQuery()) {
            if (!rows.next()) {
                return Optional.empty();
            }
            return Optional.of(new AccountLink(
                rows.getLong("user_id"),
                UUID.fromString(rows.getString("player_id")),
                rows.getString("nick"),
                Instant.parse(rows.getString("linked_at"))));
        }
    }
}
