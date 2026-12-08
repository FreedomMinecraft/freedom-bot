package ru.freedomminecraft.bot.consent;

import java.time.Instant;

/** хранилище согласий на обработку персональных данных */
public interface ConsentRepository {

    /** дал ли пользователь согласие */
    boolean hasConsent(long userId);

    /** сохранение согласия */
    void give(long userId, Instant givenAt);

    /** отзыв согласия */
    boolean revoke(long userId);
}
