package ru.freedomminecraft.bot.twofactor;

import java.time.Instant;
import java.time.Duration;
import java.util.UUID;
import ru.freedomminecraft.common.api.login.status.LoginStatus;

public record LoginAttempt(UUID requestId, UUID playerId, long userId,
                           String ip, Instant createdAt, LoginStatus status) {
    public static final Duration LIFETIME = Duration.ofMinutes(2);

    public LoginStatus statusAt(Instant now){
        if (status == LoginStatus.PENDING && !now.isBefore(createdAt.plus(LIFETIME))){
            return LoginStatus.EXPIRED;
        }
        return status;
    }

    public LoginAttempt withStatus(LoginStatus next){
        return new LoginAttempt(requestId, playerId, userId, ip, createdAt, next);
    }
}
