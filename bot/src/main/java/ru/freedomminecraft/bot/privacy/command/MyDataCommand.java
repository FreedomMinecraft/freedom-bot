package ru.freedomminecraft.bot.privacy.command;

import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class MyDataCommand implements Command {
    private final PersonalData personalData;

    public MyDataCommand(PersonalData personalData) {
        this.personalData = personalData;
    }

    @Override
    public String name() {
        return "mydata";
    }

    @Override
    public String description() {
        return "Какие данные о вас хранит бот";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Мои данные");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.BOOK);
    }

    @Override
    public MenuSection section() {
        return MenuSection.ACCOUNT;
    }

    @Override
    public Reply execute(CommandContext context) {
        if (context.chatId() != context.userId()) {
            return Reply.of(Html.line(Emoji.LOCK, "Откройте /mydata в личном чате с ботом."));
        }
        InlineKeyboard keyboard = new InlineKeyboard(List.of(List.of(DeleteDataCommand.askButton())));
        return Reply.withKeyboard(personalData.describe(context.userId()), keyboard);
    }
}
