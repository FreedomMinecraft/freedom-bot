package ru.freedomminecraft.bot.guide.serverinfo.source;

import ru.freedomminecraft.bot.guide.serverinfo.ServerInfo;

public interface ServerInfoSource {
    ServerInfo load();
}
