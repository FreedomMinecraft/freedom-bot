package ru.freedomminecraft.plugin.api;

import ru.freedomminecraft.common.api.link.LinkResult;

public enum LinkReply {
    CONFIRM_SENT("Подтвердите привязку в Telegram."),
    INVALID_CODE("Код неверный или устарел. Получите новый в боте: /link."),
    ALREADY_LINKED("Этот аккаунт уже привязан к другому Telegram."),
    TOO_MANY_ATTEMPTS("Слишком много попыток. Попробуйте позже."),
    BUSY("Бот перегружен запросами. Попробуйте позже."),
    UNAVAILABLE("Бот недоступен, попробуйте позже.");

    private final String message;

    LinkReply(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

    public boolean isSuccess() {
        return this == CONFIRM_SENT;
    }

    public static LinkReply from(LinkResult result) {
        return switch (result) {
            case CONFIRM_SENT -> CONFIRM_SENT;
            case INVALID_CODE -> INVALID_CODE;
            case ALREADY_LINKED -> ALREADY_LINKED;
            case TOO_MANY_ATTEMPTS -> TOO_MANY_ATTEMPTS;
        };
    }
}
