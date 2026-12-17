package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.Optional;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.guide.serverinfo.Link;
import ru.freedomminecraft.bot.guide.serverinfo.StaffGroup;

public class AdminsCommand extends StaffCommand {
    private final List<Link> support;

    public AdminsCommand(List<StaffGroup> admins, List<Link> support) {
        super(admins);
        this.support = List.copyOf(support);
    }

    @Override
    public String name() {
        return "admins";
    }

    @Override
    public String description() {
        return "Администрация и поддержка";
    }

    @Override
    protected String header() {
        return Html.title(Emoji.CROWN, "АДМИНИСТРАЦИЯ FREEDOM");
    }

    @Override
    protected String footer() {
        if (support.isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder(Html.subtitle(Emoji.SOS, "Нужна помощь?"));
        for (Link link : support) {
            text.append("\n").append(GuideLinks.format(link.title(), link.url()));
        }
        return text.toString();
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Администрация");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.CROWN);
    }
}
