package ru.freedomminecraft.bot.twofactor;

import ru.freedomminecraft.common.api.login.status.LoginStatus;

import java.util.Optional;
import java.util.UUID;

public interface LoginAttemptRepository {
    Optional<LoginAttempt> findByPlayer(UUID playerId);
    Optional<LoginAttempt> findByRequest(UUID requestId);
    boolean acceptOrder(UUID playerId, long userId, long order);
    void save(LoginAttempt attempt);
    void deleteByUser(long userId);
}
