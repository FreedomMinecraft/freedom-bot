package ru.freedomminecraft.bot.twofactor;

import java.util.List;
import java.util.UUID;

/** подтвержденные IP для привязанного игрового аккаунта. */
public interface TrustedIpRepository {
    boolean isTrusted(long userId, UUID playerId, String ip);

    void remember(long userId, UUID playerId, String ip);

    List<String> findByUser(long userId);

    void deleteByUser(long userId);
}
