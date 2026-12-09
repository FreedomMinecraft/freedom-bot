package ru.freedomminecraft.common.api.ping;

public record PingResponse(String status) {
    public static PingResponse ok() {
        return new PingResponse("ok");
    }
}
