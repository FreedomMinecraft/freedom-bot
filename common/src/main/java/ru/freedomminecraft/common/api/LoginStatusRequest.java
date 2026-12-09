package ru.freedomminecraft.common.api;

/** Тело POST /api/login/status: чем закончился запрос подтверждения */
public record LoginStatusRequest(String uuid) {
}
