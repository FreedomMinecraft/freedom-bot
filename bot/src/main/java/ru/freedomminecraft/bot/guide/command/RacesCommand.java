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

import ru.freedomminecraft.bot.guide.command.GuideDataSource.Race;

public final class RacesCommand implements Command {
    private final GuideDataSource source;

    public RacesCommand(GuideDataSource source){
        this.source = Objects.requireNonNull(source);
    }

    @Override
    public String name(){
        return "races";
    }

    @Override
    public String description(){
        return "Список рас и число игроков";
    }

    @Override
    public CommandGroup group(){
        return CommandGroup.GUIDE;
    }

    @Override
    public MenuSection section(){
        return MenuSection.GUIDE;
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Расы");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.TOTEM);
    }

    @Override
    public Reply execute(CommandContext context){
        return page(0, false);
    }

    Reply page(int requestedPage, boolean backToGuide) {
        String title = Html.title(Emoji.TOTEM, "РАСЫ FREEDOM") + "\n\n";
        List<List<InlineButton>> rows = new ArrayList<>();
        var snapshot = source.load();
        if (snapshot.isEmpty()) {
            return GuidePages.listReply(title + Html.line(Emoji.TIMER,
                "Данные о расах пока не получены. Попробуйте позже."), rows, backToGuide);
        }

        List<Race> races = snapshot.get().races().stream()
            .sorted(Comparator.comparing(race -> GuidePages.normalized(race.name())))
            .toList();
        if (races.isEmpty()) {
            return GuidePages.listReply(title + Html.italic("Список рас пуст."), rows, backToGuide);
        }

        int lastPage = GuidePages.lastPage(races.size());
        int page = Math.min(requestedPage, lastPage);
        StringBuilder text = new StringBuilder(title)
            .append(Html.field(Emoji.PLAYERS, "Всего рас", String.valueOf(races.size())))
            .append("\n").append(Html.italic("Число игроков каждой расы, включая тех, кто сейчас не в игре."))
            .append("\n");
        for (Race race : GuidePages.pageOf(races, page)) {
            text.append("\n").append(Html.BULLET)
                .append(Html.bold(GuidePages.shorten(race.name(), 100)))
                .append(" — ").append(race.players());
        }
        if (lastPage > 0) {
            text.append("\n\n").append(Html.italic("Страница " + (page + 1) + " из " + (lastPage + 1)));
        }
        GuidePages.navigation("races", page, lastPage, rows);
        return GuidePages.listReply(text.toString(), rows, backToGuide);
    }
}
