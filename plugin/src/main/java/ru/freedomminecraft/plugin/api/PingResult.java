package ru.freedomminecraft.plugin.api;

public enum PingResult {
    OK("Бот на связи."),
    UNAUTHORIZED("Бот не принял ключ. Проверьте api-key в config.yml."),
    TOO_MANY_REQUESTS("Бот перегружен запросами. Попробуйте позже."),
    UNAVAILABLE("Бот недоступен. Попробуйте позже.");

    private final String message;

    PingResult(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

    public static PingResult fromStatus(int status) {
        return switch (status) {
            case 200 -> OK;
            case 401 -> UNAUTHORIZED;
            case 429 -> TOO_MANY_REQUESTS;
            default -> UNAVAILABLE;
        };
    }
}
