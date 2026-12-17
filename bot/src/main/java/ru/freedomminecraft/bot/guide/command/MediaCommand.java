package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.Optional;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.guide.serverinfo.StaffGroup;

public class MediaCommand extends StaffCommand {
    public MediaCommand(List<StaffGroup> media) {
        super(media);
    }

    @Override
    public String name() {
        return "media";
    }

    @Override
    public String description() {
        return "Стримеры и блогеры сервера";
    }

    @Override
    protected String header() {
        return Html.title(Emoji.TV, "МЕДИА FREEDOM") + "\n\n"
            + Html.italic("Смотрите стримы и видео о жизни сервера на каналах наших игроков.");
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Медиа");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.TV);
    }
}
