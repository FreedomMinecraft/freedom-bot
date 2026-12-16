package ru.freedomminecraft.bot.guide.command;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;

import ru.freedomminecraft.bot.guide.command.GuideDataSource.Clan;

public final class ClansCommand implements Command {
    private final GuideDataSource source;

    public ClansCommand(GuideDataSource source) {
        this.source = Objects.requireNonNull(source);
    }

    @Override
    public String name() {
        return "clans";
    }

    @Override
    public String description() {
        return "Список кланов";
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
    public Optional<String> button() {
        return Optional.of("Кланы");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.FLAG);
    }

    @Override
    public Reply execute(CommandContext context) {
        return page(0, false);
    }

    Reply page(int requestedPage, boolean backToGuide) {
        String title = Html.title(Emoji.FLAG, "КЛАНЫ FREEDOM") + "\n\n";
        List<List<InlineButton>> rows = new ArrayList<>();
        var snapshot = source.load();
        if (snapshot.isEmpty()) {
            return GuidePages.listReply(title + Html.line(Emoji.TIMER, GuidePages.NO_DATA), rows, backToGuide);
        }

        List<Clan> clans = snapshot.get().clans().stream()
            .sorted(Comparator.comparing((Clan clan) -> GuidePages.normalized(clan.name())).thenComparing(Clan::id))
            .toList();
        if (clans.isEmpty()) {
            return GuidePages.listReply(title + Html.italic("Список кланов пуст."), rows, backToGuide);
        }

        int lastPage = GuidePages.lastPage(clans.size());
        int page = Math.min(requestedPage, lastPage);
        StringBuilder text = new StringBuilder(title)
            .append(Html.field(Emoji.PLAYERS, "Всего кланов", String.valueOf(clans.size())))
            .append("\n").append(Html.italic("Рядом с названием указан ник главы клана.")).append("\n");

        for (Clan clan : GuidePages.pageOf(clans, page)) {
            String name = GuidePages.shorten(clan.name(), 100);
            text.append("\n").append(Html.BULLET).append(Html.bold(name))
                .append(" — ").append(Html.escape(GuidePages.shorten(clan.leader(), 100)));
            rows.add(List.of(new InlineButton(Emoji.FLAG, GuidePages.shorten(name, 48),
                GuideCallbacks.cardData(page, clan.id()))));
        }
        text.append("\n\nВыберите клан ниже или введите ").append(Html.code("/clan <название>"));
        if (lastPage > 0) {
            text.append("\n\n").append(Html.italic("Страница " + (page + 1) + " из " + (lastPage + 1)));
        }
        GuidePages.navigation("clans", page, lastPage, rows);
        return GuidePages.listReply(text.toString(), rows, backToGuide);
    }
}
