package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

import ru.freedomminecraft.bot.guide.command.GuideDataSource.Clan;

public final class ClanCommand implements Command {
    private final GuideDataSource source;

    public ClanCommand(GuideDataSource source) {
        this.source = Objects.requireNonNull(source);
    }

    @Override
    public String name() {
        return "clan";
    }

    @Override
    public String description() {
        return "Карточка клана: /clan <название>";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.GUIDE;
    }

    @Override
    public MenuSection section() {
        return MenuSection.GUIDE;
    }

    @Override
    public Reply execute(CommandContext context) {
        return byName(context.argument());
    }

    private Reply byName(String argument) {
        String name = GuidePages.normalized(argument);
        if (name.isEmpty()) {
            return clanReply(Html.title(Emoji.FLAG, "ПОИСК КЛАНА") + "\n\n"
                + "Введите название клана после команды /clan.\n\n"
                + Html.code("/clan Северный ветер"), 0);
        }
        return source.load().map(snapshot -> {
            List<Clan> matches = snapshot.clans().stream()
                .filter(clan -> GuidePages.normalized(clan.name()).equals(name)).limit(2).toList();
            if (matches.size() > 1) {
                return notice(Emoji.THINKING, "Найдено несколько кланов с таким названием. Выберите клан из списка.", 0);
            }
            return matches.isEmpty() ? notice(Emoji.THINKING, "Клан не найден. Проверьте название или откройте список.", 0) : card(matches.getFirst(), 0);
        }).orElseGet(() -> notice(Emoji.TIMER, GuidePages.NO_DATA, 0));
    }

    Reply byId(UUID id, int page) {
        return source.load().map(snapshot -> snapshot.clans().stream()
                .filter(clan -> clan.id().equals(id)).findFirst().map(clan -> card(clan, page))
                .orElseGet(() -> notice(Emoji.WARNING, "Клан больше недоступен. Откройте список заново.", page)))
            .orElseGet(() -> notice(Emoji.TIMER, GuidePages.NO_DATA, page));
    }

    private Reply notice(Emoji emoji, String message, int page) {
        return clanReply(Html.title(Emoji.FLAG, "КЛАНЫ FREEDOM") + "\n\n" + Html.line(emoji, message), page);
    }

    private Reply card(Clan clan, int page) {
        String deputies = clan.deputies().isEmpty() ? "нет" : String.join(", ", clan.deputies());
        String description = clan.description().isBlank()
            ? Html.italic("Глава клана пока не добавил описание.")
            : Html.quote(GuidePages.shorten(clan.description(), 1000));

        String text = Html.title(Emoji.FLAG, "КЛАН — «" + GuidePages.shorten(clan.name(), 120) + "»") + "\n\n"
            + Html.field(Emoji.CROWN, "Глава", GuidePages.shorten(clan.leader(), 100)) + "\n"
            + Html.field(Emoji.STAR, "Заместители", GuidePages.shorten(deputies, 250)) + "\n"
            + Html.field(Emoji.PLAYERS, "Участников", String.valueOf(clan.members())) + "\n\n"
            + Html.subtitle(Emoji.BOOK, "ОПИСАНИЕ КЛАНА") + "\n\n"
            + description;
        return clanReply(text, page);
    }

    private Reply clanReply(String text, int page) {
        InlineButton back = new InlineButton(Emoji.BACK, "К списку кланов", GuideCallbacks.pageData("clans", page));
        return Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(back))));
    }
}
