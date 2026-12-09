package ru.freedomminecraft.common.api.link;

/** Тело POST /api/link: игрок ввел в игре /tglink <код> */
public record LinkRequest(String code, String uuid, String nick) {
}
