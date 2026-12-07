package ru.freedomminecraft.common.api;

/** Тело POST /api/link: игрок ввел в игре /tglink <код> */
public record LinkRequest(String code, String uuid, String nick) {
}
