package ru.freedomminecraft.common.api.login.status;

/** Состояние запроса подверждения входа */
public enum LoginStatus {
    /** Владелец еще не ответил */
    PENDING,
    /** "Это я": IP запомнен, игрока размораживаем */
    CONFIRMED,
    /** "Не я": игрока кикаем */
    DENIED,
    /** Ответа не было 2 минуты или запроса нет */
    EXPIRED
}
