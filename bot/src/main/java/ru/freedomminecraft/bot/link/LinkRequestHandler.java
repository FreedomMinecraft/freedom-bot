package ru.freedomminecraft.bot.link;

import java.util.UUID;

import ru.freedomminecraft.common.api.link.LinkResult;

/** Кто обрабатывает код, введённый в игре */
@FunctionalInterface
public interface LinkRequestHandler {
    LinkResult request(String code, UUID playerId, String nick);
}
