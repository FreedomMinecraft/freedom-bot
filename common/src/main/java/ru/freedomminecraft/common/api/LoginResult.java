package ru.freedomminecraft.common.api;

/** Ответ бота плагину на вход игрока */
public enum LoginResult {
    /** Аккаунт не привязан к TG: пускаем */
    NOT_LINKED,
    /** IP уже подтвержден владельцем: пускаем */
    KNOWN_IP,
    /** IP новый: владельцу отправляется запрос "Это вы", игрок ждет ответа замороженным */
    CONFIRM_SENT
}
