package ru.freedomminecraft.common.api;

public record PingResponse(String status) {
    public static PingResponse ok() {
        return new PingResponse("ok");
    }
}
