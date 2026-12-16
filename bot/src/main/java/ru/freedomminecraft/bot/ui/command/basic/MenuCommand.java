package ru.freedomminecraft.bot.ui.command.basic;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class MenuCommand implements Command {
    private final MainMenu menu;

    public MenuCommand(MainMenu menu) {
        this.menu = menu;
    }

    @Override
    public String name() {
        return "menu";
    }

    @Override
    public String description() {
        return "Главное меню с кнопками";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context) {
        return menu.build();
    }
}
