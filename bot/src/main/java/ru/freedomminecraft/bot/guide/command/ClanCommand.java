package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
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
            return Reply.of("Использование: " + Html.code("/clan <название>") + ". Список: /clans.");
        }
        return source.load().map(snapshot -> {
            List<Clan> matches = snapshot.clans().stream()
                .filter(clan -> GuidePages.normalized(clan.name()).equals(name)).limit(2).toList();
            if (matches.size() > 1) {
                return clanReply("Найдено несколько кланов с таким названием. Выберите нужный из списка.", 0);
            }
            return matches.isEmpty() ? clanReply("Клан не найден.", 0) : card(matches.getFirst(), 0);
        }).orElseGet(() -> clanReply(GuidePages.NO_DATA, 0));
    }

    Reply byId(UUID id, int page) {
        return source.load().map(snapshot -> snapshot.clans().stream()
                .filter(clan -> clan.id().equals(id)).findFirst().map(clan -> card(clan, page))
                .orElseGet(() -> clanReply("Клан больше не доступен.", page)))
            .orElseGet(() -> clanReply(GuidePages.NO_DATA, page));
    }

    private Reply card(Clan clan, int page) {
        String deputies = clan.deputies().isEmpty() ? "нет" : String.join(", ", clan.deputies());
        String description = clan.description().isBlank() ? "Пока нет." : clan.description();
        return clanReply(Html.bold(GuidePages.shorten(clan.name(), 120))
            + "\n\nГлава: " + Html.escape(GuidePages.shorten(clan.leader(), 100))
            + "\nЗаместители: " + Html.escape(GuidePages.shorten(deputies, 250))
            + "\nУчастников: " + clan.members()
            + "\n\nОписание: " + Html.escape(GuidePages.shorten(description, 1000)), page);
    }

    private Reply clanReply(String text, int page) {
        return Reply.withKeyboard(text, new InlineKeyboard(List.of(
            List.of(new InlineButton("⬅️ К списку", GuideCallbacks.pageData("clans", page)))
        )));
    }
}
