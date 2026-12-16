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
    public Reply execute(CommandContext context){
        String text = Html.title(Emoji.WAVE, "ДОБРО ПОЖАЛОВАТЬ НА FREEDOM!") + "\n\n"
            + "Я бот сервера — со мной вы не пропустите главное:\n\n"
            + Emoji.COMPASS.html() + " • Путеводитель: администрация, ивенторы, медиа и чаты\n"
            + Emoji.BELL.html() + " • Новости по подписке: ивенты, розыгрыши, важное\n"
            + Emoji.SHIELD.html() + " • Защита игрового аккаунта через Telegram (скоро)\n\n"
            + "Выберите кнопку ниже или смотрите все команды — /help";
        return new Reply(text, menu.build().keyboard());
    }
}
