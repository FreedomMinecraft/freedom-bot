package ru.freedomminecraft.common.api.login;

/** Тело POST /api/login: игрок зашел на сервер с этого IP */
public record LoginRequest(String uuid, String ip, long attemptOrder) {
}
