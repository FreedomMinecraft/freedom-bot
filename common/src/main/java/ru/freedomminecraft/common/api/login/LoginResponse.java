package ru.freedomminecraft.common.api.login;

/** Ответ на POST /api/login. Для CONFIRM_SENT содержит requestId. */
public record LoginResponse(LoginResult result, String requestId) {
}
