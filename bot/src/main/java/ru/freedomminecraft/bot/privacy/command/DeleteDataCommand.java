package ru.freedomminecraft.bot.privacy.command;

import java.util.List;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class DeleteDataCommand implements Command, CallbackHandler {
    static final String PREFIX = "deletedata";
    static final String ASK = "ask";
    static final String YES = "yes";
    static final String NO = "no";
    static final String QUESTION = "Удалить все ваши данные?\n\n"
        + "Будут удалены согласие на обработку, подписки на новости, привязка игрового аккаунта, "
        + "код привязки и подтвержденные IP. Вернуть их нельзя.";
    static final String DELETED = "Готово: ваши данные удалены, согласие отозвано.";
    static final String KEPT = "Удаление отменено, данные на месте.";
    static final String OUTDATED = "Кнопка устарела. Откройте /mydata еще раз.";

    private final PersonalData personalData;

    public DeleteDataCommand(PersonalData personalData) {
        this.personalData = personalData;
    }

    @Override
    public String name() {
        return "deletedata";
    }

    @Override
    public String description() {
        return "Удалить все свои данные";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context) {
        if (context.chatId() != context.userId()){
            return Reply.of("Откройте /deletedata в личном чате с ботом.");
        }
        return confirmation();
    }

    public static InlineButton askButton() {
        return new InlineButton("🗑 Удалить мои данные", PREFIX + SEPARATOR + ASK);
    }

    static Reply confirmation() {
        InlineButton yes = new InlineButton("✅ Да, удалить", PREFIX + SEPARATOR + YES);
        InlineButton no = new InlineButton("Отмена", PREFIX + SEPARATOR + NO);
        return Reply.withKeyboard(QUESTION, new InlineKeyboard(List.of(List.of(yes, no))));
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        if (context.chatId() != context.userId()){
            return CallbackResult.notice("Удаление доступно только в личном чате с ботом.");
        }
        String payload = context.payload();
        if (ASK.equals(payload)) {
            return CallbackResult.update(confirmation());
        }
        if (YES.equals(payload)) {
            personalData.deleteAll(context.userId());
            return CallbackResult.update(Reply.of(DELETED));
        }
        if (NO.equals(payload)) {
            return CallbackResult.update(Reply.of(KEPT));
        }
        return CallbackResult.notice(OUTDATED);
    }
}
