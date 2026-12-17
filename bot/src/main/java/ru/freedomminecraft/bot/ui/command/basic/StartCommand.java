package ru.freedomminecraft.bot.ui.command.basic;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class StartCommand implements Command {

    private final MainMenu menu;

    public StartCommand(MainMenu menu) {
        this.menu = menu;
    }

    @Override
    public String name() {
        return "start";
    }

    @Override
    public String description(){
        return "Начать работу с ботом";
    }

    @Override
    public CommandGroup group(){
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context) {
        String text = Html.title(Emoji.WAVE, "ДОБРО ПОЖАЛОВАТЬ НА FREEDOM!") + "\n\n"
            + "Я помощник Minecraft-сервера " + Html.bold("FREEDOM") + "!\n\n"
            + Html.line(Emoji.COMPASS, "Изучайте расы, кланы и команду сервера.") + "\n"
            + Html.line(Emoji.SHIELD, "Защитите свой игровой аккаунт через Telegram.") + "\n"
            + Html.line(Emoji.BELL, "Получайте важные новости, анонсы ивентов и розыгрышей.") + "\n\n"
            + Html.line(Emoji.BOOK, "Все доступные команды — /help") + "\n\n"
            + Html.italic("Выберите интересующий вас раздел ниже.");

        return new Reply(text, menu.build().keyboard());
    }
}
