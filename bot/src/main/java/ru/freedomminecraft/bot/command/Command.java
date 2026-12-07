package ru.freedomminecraft.bot.command;

import ru.freedomminecraft.bot.reply.Reply;

import java.awt.*;
import java.util.Optional;

public interface Command {
    String name();
    /**Обычный текст, без разметки*/
    String description();
    /**Ответ бота в разметке HTML
     * Данные и ввод через Html.escape()
     */
    Reply execute(CommandContext context);

    default CommandGroup group() {
        return CommandGroup.OTHER;
    }

    /** Надпись на кнопке в главном меню. Пусто — кнопки у команды нет. */
    default Optional<String> button() {
        return Optional.empty();
    }

    default MenuSection section(){
        return MenuSection.MAIN;
    }
}
