package ru.freedomminecraft.bot.command.link;

import java.time.Instant;
import java.util.UUID;

import ru.freedomminecraft.bot.command.CommandContext;
import ru.freedomminecraft.bot.dialog.Dialog;
import ru.freedomminecraft.bot.reply.Reply;

/** Шаг "ждем подтверждения": код введен в игре, владелец Telegram должен нажать "Да" или "Нет" */
record WaitingForConfirmation(UUID playerId, String nick, Instant deadline) implements Dialog{

    @Override
    public Reply onText(CommandContext context) {
        return AccountLinking.question(playerId, nick);
    }
}
