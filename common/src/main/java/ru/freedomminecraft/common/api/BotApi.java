package ru.freedomminecraft.common.api;



public final class BotApi {
    /** Заголовок запроса с секретным ключом API */
    public static final String KEY_HEADER = "X-Api-Key";
    /** Адрес проверки связи: бот отвечает, что он на месте */
    public static final String PING_PATH = "/api/ping";
    /** Адрес привязки: плагин передаёт код, введённый игроком */
    public static final String LINK_PATH = "/api/link";
    /** Адрес проверки входа: плагин сообщает, что игрок зашел на сервер с таким-то IP */
    public static final String LOGIN_PATH = "/api/login";
    /** Адрес статуса входа: плагин спрашивает, ответил ли игрок в Telegram */
    public static final String LOGIN_STATUS_PATH = "/api/login/status";
    /** Адрес для обновления списка рас и числа игроков. */
    public static final String RACE_SNAPSHOT_PATH = "/api/guide/races";
    /** Адрес для обновления серверных данных кланов. */
    public static final String CLAN_SNAPSHOT_PATH = "/api/guide/clans";

    private BotApi(){}
}
