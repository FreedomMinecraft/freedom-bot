package ru.freedomminecraft.bot.menu;

import java.util.ArrayList;
import java.util.List;

import ru.freedomminecraft.bot.callback.CallbackHandler;
import ru.freedomminecraft.bot.command.Command;
import ru.freedomminecraft.bot.command.CommandRegistry;
import ru.freedomminecraft.bot.format.Emoji;
import ru.freedomminecraft.bot.format.Html;
import ru.freedomminecraft.bot.reply.InlineButton;
import ru.freedomminecraft.bot.reply.InlineKeyboard;
import ru.freedomminecraft.bot.reply.Reply;


public class MainMenu {
    public static final String PREFIX = "menu";
    static final String TITLE = Html.title(Emoji.COMPASS, "ГЛАВНОЕ МЕНЮ");

    private final CommandRegistry registry;

    public MainMenu(CommandRegistry registry) {
        this.registry = registry;
    }

    public Reply build() {
        List<List<InlineButton>> rows = new ArrayList<>();
        for (Command command : registry.all()) {
            if (command.button().isPresent()) {
                String data = PREFIX + CallbackHandler.SEPARATOR + command.name();
                rows.add(List.of(new InlineButton(command.button().get(), data)));
            }
        }
        if (rows.isEmpty()) {
            return Reply.of(TITLE + "\n\nКнопок пока нет. Все команды — /help");
        }
        return Reply.withKeyboard(TITLE + "\n\nВыберите, что открыть:", new InlineKeyboard(rows));
    }
}
