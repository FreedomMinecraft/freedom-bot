package ru.freedomminecraft.bot.dialog;

import ru.freedomminecraft.bot.command.CommandContext;
import ru.freedomminecraft.bot.reply.Reply;

public interface Dialog {
    /** Ответ на обычный текст (не команду), пока пользователь на этом шаге. Текст - в {@code context.argument()} */
    Reply onText(CommandContext context);

    /** Пользователь отменил диалог: убрать то, что шаг успел создать */
    default void onCancel(long userId){
    }
}
