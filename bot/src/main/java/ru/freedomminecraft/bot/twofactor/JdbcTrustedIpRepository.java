package ru.freedomminecraft.bot.twofactor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import ru.freedomminecraft.bot.storage.StorageException;

public class JdbcTrustedIpRepository implements TrustedIpRepository{
    private final Connection connection;

    public JdbcTrustedIpRepository(Connection connection){
        this.connection = Objects.requireNonNull(connection);
        createTableIfMissing();
    }

    private void createTableIfMissing(){
        String sql = """
            CREATE TABLE IF NOT EXISTS trusted_ips (
                user_id   BIGINT NOT NULL,
                player_id TEXT   NOT NULL,
                ip        TEXT   NOT NULL,
                PRIMARY KEY (user_id, player_id, ip)
            )
            """;
        try (Statement statement = connection.createStatement()){
            statement.execute(sql);
        } catch (SQLException e){
            throw new StorageException("Не удалось создать таблицу подтвержденных IP", e);
        }
    }

    private static void validate(UUID playerId, String ip){
        Objects.requireNonNull(playerId);
        Objects.requireNonNull(ip);
        if (ip.isBlank()) {
            throw new IllegalArgumentException("Пустой IP");
        }
    }

    private static void bind(PreparedStatement statement, long userId,
                             UUID playerId, String ip) throws SQLException{
        statement.setLong(1, userId);
        statement.setString(2, playerId.toString());
        statement.setString(3, ip);
    }

    @Override
    public synchronized boolean isTrusted(long userId, UUID playerId, String ip){
        validate(playerId, ip);
        String sql = "SELECT 1 FROM trusted_ips WHERE user_id = ? AND player_id = ? AND ip = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            bind(statement, userId, playerId, ip);
            try (ResultSet rows = statement.executeQuery()){
                return rows.next();
            }
        } catch (SQLException e){
            throw new StorageException("Не удалось проверить подтвержденный IP", e);
        }
    }

    @Override
    public synchronized void remember(long userId, UUID playerId, String ip){
        validate(playerId, ip);
        String sql = """
            INSERT INTO trusted_ips (user_id, player_id, ip)
            VALUES (?, ?, ?)
            ON CONFLICT (user_id, player_id, ip) DO NOTHING
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            bind(statement, userId, playerId, ip);
            statement.executeUpdate();
        } catch (SQLException e){
            throw new StorageException("Не удалось сохранить подтвержденный IP", e);
        }
    }

    @Override
    public synchronized List<String> findByUser(long userId){
        String sql = "SELECT DISTINCT ip FROM trusted_ips WHERE user_id = ? ORDER BY ip";
        List<String> ips = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setLong(1, userId);
            try (ResultSet rows = statement.executeQuery()){
                while (rows.next()){
                    ips.add(rows.getString("ip"));
                }
            }
        } catch (SQLException e){
            throw new StorageException("Не удалось прочитать подтвержденные IP", e);
        }
        return List.copyOf(ips);
    }

    @Override
    public synchronized void deleteByUser(long userId){
        String sql = "DELETE FROM trusted_ips WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setLong(1, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Не удалось удалить подтвержденные IP", e);
        }
    }
}
