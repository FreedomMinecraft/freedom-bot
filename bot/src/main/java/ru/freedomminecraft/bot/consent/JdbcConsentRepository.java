package ru.freedomminecraft.bot.consent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;

import ru.freedomminecraft.bot.storage.StorageException;

public class JdbcConsentRepository implements ConsentRepository{
    private final Connection connection;

    public JdbcConsentRepository(Connection connection){
        this.connection = connection;
        createTableIfMissing();
    }

    private void createTableIfMissing(){
        String sql = """
            CREATE TABLE IF NOT EXISTS consents (
                user_id  BIGINT PRIMARY KEY,
                given_at TEXT   NOT NULL
            )
            """;
        try (Statement statement = connection.createStatement()){
            statement.execute(sql);
        } catch (SQLException e){
            throw new StorageException("Не удалось создать таблицу согласий", e);
        }
    }

    public synchronized boolean hasConsent(long userId){
        String sql = "SELECT 1 FROM consents WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setLong(1, userId);
            try (ResultSet rows = statement.executeQuery()){
                return rows.next();
            }
        } catch (SQLException e){
            throw new StorageException("Не удалось прочитать согласие пользователя " + userId, e);
        }
    }

    @Override
    public synchronized void give(long userId, Instant givenAt){
        if (hasConsent(userId)){
            return;
        }
        String sql = "INSERT INTO consents (user_id, given_at) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setLong(1, userId);
            statement.setString(2, givenAt.toString());
            statement.executeUpdate();
        } catch (SQLException e){
            throw new StorageException("Не удалось сохранить согласие пользователя " + userId, e);
        }
    }

    @Override
    public synchronized boolean revoke(long userId){
        String sql = "DELETE FROM consents WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setLong(1, userId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e){
            throw new StorageException("Не удалось отозвать согласие пользователя " + userId, e);
        }
    }
}
