package ru.freedomminecraft.common.api.link;

/** Ответ бота плагину на попытку привязки (POST /api/link) */
public enum LinkResult {
    /** Код верный: владельцу Telegram отправлен вопрос "Привязать к нику X?" */
    CONFIRM_SENT,
    /** Кода нет, он истек или уже использован */
    INVALID_CODE,
    /** Этот игровой аккаунт уже привязан к другому Telegram */
    ALREADY_LINKED,
    /** Слишком много неверных кодов подряд */
    TOO_MANY_ATTEMPTS
}
