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

    Reply page(int requestedPage, boolean backToGuide){
        return source.load().map(snapshot -> {
            List<Race> races = snapshot.races().stream()
                .sorted(Comparator.comparing(race -> GuidePages.normalized(race.name()))).toList();
            int lastPage = GuidePages.lastPage(races.size());
            int page = Math.min(requestedPage, lastPage);
            StringBuilder text = new StringBuilder(Html.bold("Расы")).append("\n\n");
            if (races.isEmpty()){
                text.append("Список рас пуст.");
            }
            for (Race race : GuidePages.pageOf(races, page)){
                text.append(Html.BULLET).append(Html.escape(GuidePages.shorten(race.name(), 100)))
                    .append(" — ").append(race.players()).append('\n');
            }
            List<List<InlineButton>> rows = new ArrayList<>();
            GuidePages.navigation("races", page, lastPage, rows);
            return GuidePages.listReply(text.toString().strip(), rows, backToGuide);
        }).orElseGet(()-> GuidePages.listReply(GuidePages.NO_DATA, new ArrayList<>(), backToGuide));
    }
}
