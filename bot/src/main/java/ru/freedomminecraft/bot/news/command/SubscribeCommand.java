package ru.freedomminecraft.bot.news.command;

import java.util.Optional;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class SubscribeCommand implements Command {
    private final SubscriptionMenu menu;

    public SubscribeCommand(SubscriptionMenu menu){
        this.menu = menu;
    }

    @Override
    public String name(){
        return "subscribe";
    }

    @Override
    public String description(){
        return "Выбрать, какие новости присылать";
    }

    @Override
    public CommandGroup group(){
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context){
        return menu.menuFor(context.userId());
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Подписки");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.BELL);
    }
}
