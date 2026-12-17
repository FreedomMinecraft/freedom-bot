package ru.freedomminecraft.bot.privacy.command;

import java.util.List;

import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class DeleteDataCommand implements Command, CallbackHandler {
    static final String PREFIX = "deletedata";
    static final String ASK = "ask";
    static final String YES = "yes";
    static final String NO = "no";

    static final String QUESTION = Html.title(Emoji.TRASH, "УДАЛЕНИЕ ДАННЫХ") + "\n\n"
        + "Удалить ваши данные из бота и отозвать согласие на их обработку?\n\n"
        + Html.line(Emoji.BELL, "Бот отключит все подписки на новости.") + "\n"
        + Html.line(Emoji.LINK, "Игровой аккаунт будет отвязан, код привязки станет недействительным.") + "\n"
        + Html.line(Emoji.SHIELD, "Бот удалит подтверждённые IP-адреса и последний запрос входа.") + "\n\n"
        + Html.quote("Восстановить эти данные нельзя. Сам аккаунт Minecraft останется у вас.");

    static final String DELETED = Html.title(Emoji.CHECK, "ДАННЫЕ УДАЛЕНЫ") + "\n\n"
        + "Согласие на обработку данных отозвано. Подписки отключены, привязка удалена.\n\n"
        + Html.line(Emoji.COMPASS, "Главное меню — /menu");

    static final String KEPT = Html.title(Emoji.SHIELD, "УДАЛЕНИЕ ОТМЕНЕНО") + "\n\n"
        + "Все ваши данные остались без изменений.\n\n"
        + Html.line(Emoji.BOOK, "Мои данные — /mydata");

    static final String OUTDATED = "Кнопка устарела. Откройте /mydata ещё раз.";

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
        if (context.chatId() != context.userId()) {
            return Reply.of(Html.line(Emoji.LOCK, "Откройте /deletedata в личном чате с ботом."));
        }
        return confirmation();
    }

    public static InlineButton askButton() {
        return new InlineButton(Emoji.TRASH, "Удалить мои данные", PREFIX + SEPARATOR + ASK);
    }

    static Reply confirmation() {
        InlineButton yes = new InlineButton(Emoji.TRASH, "Удалить данные", PREFIX + SEPARATOR + YES);
        InlineButton no = new InlineButton(Emoji.CROSS, "Отмена", PREFIX + SEPARATOR + NO);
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
            return CallbackResult.update(MainMenu.withBack(Reply.of(DELETED), MenuSection.MAIN));
        }
        if (NO.equals(payload)) {
            return CallbackResult.update(MainMenu.withBackToCommand(Reply.of(KEPT), "mydata"));
        }
        return CallbackResult.notice(OUTDATED);
    }
}
