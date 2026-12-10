package ru.freedomminecraft.common.api.login.status;

/** Тело POST /api/login/status: чем закончился запрос подтверждения */
public record LoginStatusRequest(String uuid, String requestId) {
}
