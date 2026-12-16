package ru.freedomminecraft.bot.privacy.command;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class ConsentCommand implements Command, CallbackHandler {
    static final String PREFIX = "consent";
    static final String AGREE = "yes";
    public static final String POLICY_URL = "https://github.com/FreedomMinecraft/freedom-bot/blob/main/PRIVACY.md";
    static final String GIVEN = "Спасибо, согласие сохранено. Теперь можно привязать аккаунт: /link";
    static final String ALREADY_GIVEN = "Вы уже дали согласие на обработку данных.";
    static final String OUTDATED = "Кнопка устарела. Откройте /consent еще раз.";

    private final ConsentRepository consents;
    private final Clock clock;

    public ConsentCommand(ConsentRepository consents, Clock clock) {
        this.consents = consents;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "consent";
    }

    @Override
    public String description() {
        return "Согласие на обработку данных";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Обработка данных");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.SHIELD);
    }

    @Override
    public MenuSection section() {
        return MenuSection.ACCOUNT;
    }

    @Override
    public Reply execute(CommandContext context) {
        if (consents.hasConsent(context.userId())) {
            return Reply.of(ALREADY_GIVEN);
        }
        return offer();
    }

    public static Reply offer() {
        String text = Html.title(Emoji.SHIELD, "СОГЛАСИЕ НА ОБРАБОТКУ ДАННЫХ") + "\n\n"
            + "Чтобы привязать игровой аккаунт, бот хранит:\n"
            + Html.BULLET + "ваш Telegram id\n"
            + Html.BULLET + "ник и UUID игрока Minecraft\n"
            + Html.BULLET + "одноразовый код привязки (до 10 минут)\n"
            + Html.BULLET + "подтверждённые IP входа (при использовании второго фактора)\n\n"
            + "Данные не передаются третьим лицам. Отозвать согласие и удалить данные можно в любой момент.\n\n"
            + "Подробно: " + Html.link("политика обработки данных", POLICY_URL);
        InlineButton agree = new InlineButton("✅ Согласен", PREFIX + SEPARATOR + AGREE);
        return Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(agree))));
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        if (!AGREE.equals(context.payload())) {
            return CallbackResult.notice(OUTDATED);
        }
        consents.give(context.userId(), clock.instant());
        return CallbackResult.update(Reply.of(GIVEN));
    }
}
