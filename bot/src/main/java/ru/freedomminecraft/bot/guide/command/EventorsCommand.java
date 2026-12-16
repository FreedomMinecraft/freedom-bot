package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.Optional;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.guide.serverinfo.StaffGroup;

public class EventorsCommand extends StaffCommand {
    public EventorsCommand(List<StaffGroup> eventors) {
        super(eventors);
    }

    @Override
    public String name() {
        return "eventors";
    }

    @Override
    public String description() {
        return "Ивенторы сервера";
    }

    @Override
    protected String header() {
        return Html.title(Emoji.PARTY, "ИВЕНТОРЫ FREEDOM") + "\n\n"
            + Html.italic("Эти игроки придумывают и проводят ивенты на сервере.");
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Ивенторы");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.PARTY);
    }
}
