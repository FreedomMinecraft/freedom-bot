package ru.freedomminecraft.bot.link.code;

import java.util.Optional;

public interface LinkCodeRepository {
    /** Сохранить код. Старый код этого пользователя удаляется */
    void save(PendingCode pending);

    Optional<PendingCode> findByCode(LinkCode code);

    /** @return true, если код был */
    boolean deleteByUser(long userId);
}
