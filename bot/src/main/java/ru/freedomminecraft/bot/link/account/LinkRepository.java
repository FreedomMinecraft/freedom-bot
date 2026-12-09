package ru.freedomminecraft.bot.link.account;

import java.util.Optional;
import java.util.UUID;

/**
 * Хранилище привязок игровых аккаунтов к Telegram.
 * Привязка telegram account to player
 */
public interface LinkRepository {
    /**
     * Сохранить привязку.
     *
     * @throws IllegalStateException если пользователь или игрок уже привязан
     * */
    void save(AccountLink link);

    /** Привязка Telegram account */
    Optional<AccountLink> findByUser(long userId);

    /** Привязка player */
    Optional<AccountLink> findByPlayer(UUID playerId);

    /**
     * Отвязать акк пользователя: удалить все данные о привязке.
     *
     * @return {@code true}, если привязка была удалена
     */
    boolean unlink(long userId);
}
