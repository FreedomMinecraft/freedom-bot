package ru.freedomminecraft.bot.guide.command;

import java.util.UUID;
import java.util.function.IntFunction;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.reply.Reply;

public final class GuideCallbacks implements CallbackHandler {
    private static final String PREFIX = "guide";
    private static final String OUTDATED = "Кнопка устарела. Откройте /clans или /races заново.";

    private final RacesCommand races;
    private final ClansCommand clans;
    private final ClanCommand clan;

    public GuideCallbacks(RacesCommand races, ClansCommand clans, ClanCommand clan) {
        this.races = races;
        this.clans = clans;
        this.clan = clan;
    }

    static String pageData(String kind, int page) {
        return PREFIX + SEPARATOR + kind + "." + page;
    }

    static String cardData(int page, UUID id) {
        return PREFIX + SEPARATOR + "clan." + page + "." + id;
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        String[] parts = context.payload().split("\\.", 2);
        if (parts.length != 2) {
            return CallbackResult.notice(OUTDATED);
        }
        try {
            return switch (parts[0]) {
                case "races" -> pageCallback(parts[1], page -> races.page(page, true));
                case "clans" -> pageCallback(parts[1], page -> clans.page(page, true));
                case "clan" -> clanCallback(parts[1], context);
                default -> CallbackResult.notice(OUTDATED);
            };
        } catch (IllegalArgumentException ex) {
            return CallbackResult.notice(OUTDATED);
        }
    }

    private static CallbackResult pageCallback(String argument, IntFunction<Reply> show) {
        int page = Integer.parseInt(argument);
        return page < 0 ? CallbackResult.notice(OUTDATED) : CallbackResult.update(show.apply(page));
    }

    private CallbackResult clanCallback(String argument, CallbackContext context) {
        String[] parts = argument.split("\\.", 2);
        // Старые кнопки не содержат номера страницы.
        int page = parts.length == 1 ? 0 : Integer.parseInt(parts[0]);
        if (page < 0) {
            return CallbackResult.notice(OUTDATED);
        }
        UUID id = UUID.fromString(parts[parts.length - 1]);
        return CallbackResult.update(clan.byId(id, page,
            new CommandContext(context.chatId(), context.userId(), "")));
    }
}
