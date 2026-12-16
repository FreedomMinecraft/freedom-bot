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
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.format.Emoji;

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
        return source.load().map(snapshot -> {
            List<Clan> clans = snapshot.clans().stream()
                .sorted(Comparator.comparing((Clan clan) -> GuidePages.normalized(clan.name())).thenComparing(Clan::id))
                .toList();
            int lastPage = GuidePages.lastPage(clans.size());
            int page = Math.min(requestedPage, lastPage);
            StringBuilder text = new StringBuilder(Html.bold("Кланы")).append("\n\n");
            List<List<InlineButton>> rows = new ArrayList<>();
            if (clans.isEmpty()) {
                text.append("Список кланов пуст.");
            } else {
                text.append("Выберите клан или введите ").append(Html.code("/clan <название>"))
                    .append(".\n\n");
            }
            for (Clan clan : GuidePages.pageOf(clans, page)) {
                String name = GuidePages.shorten(clan.name(), 100);
                text.append(Html.BULLET).append(Html.escape(name)).append('\n');
                rows.add(List.of(new InlineButton(GuidePages.shorten(name, 48), GuideCallbacks.cardData(page, clan.id()))));
            }
            GuidePages.navigation("clans", page, lastPage, rows);
            return GuidePages.listReply(text.toString().strip(), rows, backToGuide);
        }).orElseGet(() -> GuidePages.listReply(GuidePages.NO_DATA, new ArrayList<>(), backToGuide));
    }
}
