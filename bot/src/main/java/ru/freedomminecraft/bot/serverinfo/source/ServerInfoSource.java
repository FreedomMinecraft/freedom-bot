package ru.freedomminecraft.bot.serverinfo.source;

import ru.freedomminecraft.bot.serverinfo.ServerInfo;

public interface ServerInfoSource {
    ServerInfo load();
}
