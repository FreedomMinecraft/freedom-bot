package ru.freedomminecraft.bot.guide.command;

import java.net.URI;
import java.util.Locale;

import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;

final class GuideLinks {
    private GuideLinks() {}

    static String format(String title, String url) {
        return icon(url).html() + " • " + Html.link(title, url);
    }

    private static Emoji icon(String url) {
        String host;
        try {
            host = URI.create(url).getHost();
        } catch (IllegalArgumentException e) {
            return Emoji.LINK;
        }
        if (host == null) {
            return Emoji.LINK;
        }
        host = host.toLowerCase(Locale.ROOT);
        if (host.startsWith("www.")) {
            host = host.substring(4);
        }
        return switch (host) {
            case "t.me", "telegram.me" -> Emoji.TELEGRAM;
            case "discord.gg", "discord.com" -> Emoji.DISCORD;
            case "vk.com", "vk.ru" -> Emoji.VK;
            case "youtube.com", "youtu.be" -> Emoji.YOUTUBE;
            case "twitch.tv" -> Emoji.TWITCH;
            default -> Emoji.LINK;
        };
    }
}
