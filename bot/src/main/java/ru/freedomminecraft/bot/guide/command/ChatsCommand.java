package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.guide.serverinfo.Chat;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class ChatsCommand implements Command {
    private final List<Chat> chats;

    public ChatsCommand(List<Chat> chats){
        this.chats = List.copyOf(chats);
    }

    @Override
    public String name(){
        return "chats";
    }

    @Override
    public String description(){
        return "Чаты и каналы сервера";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.GUIDE;
    }

    @Override
    public MenuSection section(){
        return MenuSection.GUIDE;
    }

    @Override
    public Reply execute(CommandContext context) {
        StringBuilder text = new StringBuilder(Html.title(Emoji.SPEECH, "ЧАТЫ И КАНАЛЫ FREEDOM"));
        if (chats.isEmpty()) {
            return Reply.of(text.append("\n\n").append(Html.italic("Список пока пуст.")).toString());
        }
        for (Chat chat : chats) {
            text.append("\n\n").append(GuideLinks.format(chat.name(), chat.url()));
            if (!chat.description().isBlank()) {
                text.append(" — ").append(Html.escape(chat.description()));
            }
        }
        return Reply.of(text.toString());
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Чаты и каналы");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.SPEECH);
    }
}
