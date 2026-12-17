package ru.freedomminecraft.bot.ui.command;

import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.Reply;

public final class SystemMessages {
    private static final int MAX_NAME_LENGTH = 64;

    private SystemMessages() {}

    public static Reply unknownCommand(String name) {
        return Reply.of(Html.title(Emoji.THINKING, "КОМАНДА НЕ НАЙДЕНА") + "\n\n"
            + Html.field(Emoji.ROBOT, "Команда", displayName(name)) + "\n\n"
            + Html.line(Emoji.BOOK, "Список команд — /help") + "\n"
            + Html.line(Emoji.COMPASS, "Главное меню — /menu"));
    }

    static Reply commandFailed(String name) {
        return Reply.of(Html.title(Emoji.TOOLS, "ОШИБКА ВЫПОЛНЕНИЯ КОМАНДЫ") + "\n\n"
            + Html.field(Emoji.ROBOT, "Команда", displayName(name)) + "\n\n"
            + Html.line(Emoji.TIMER, "Попробуйте ещё раз чуть позже."));
    }

    static Reply dialogFailed() {
        return Reply.of(Html.title(Emoji.TOOLS, "ОШИБКА В ДИАЛОГЕ") + "\n\n"
            + Html.line(Emoji.WARNING, "Не удалось обработать сообщение. Отправьте его ещё раз.") + "\n"
            + Html.line(Emoji.CROSS, "Отменить действие — /cancel"));
    }

    private static String displayName(String name) {
        String text = name.replaceAll("\\s+", " ");
        if (text.codePointCount(0, text.length()) > MAX_NAME_LENGTH) {
            text = text.substring(0, text.offsetByCodePoints(0, MAX_NAME_LENGTH)) + "…";
        }
        return "/" + text;
    }
}
