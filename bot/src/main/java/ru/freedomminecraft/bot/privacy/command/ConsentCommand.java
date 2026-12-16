package ru.freedomminecraft.bot.privacy.command;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.command.LinkCommand;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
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

public class ConsentCommand implements Command, CallbackHandler {
    static final String PREFIX = "consent";
    static final String AGREE = "yes";
    public static final String POLICY_URL = "https://github.com/FreedomMinecraft/freedom-bot/blob/main/PRIVACY.md";
    static final String GIVEN =
        Html.title(Emoji.SHIELD, "ОБРАБОТКА ДАННЫХ") + "\n\n"
            + Html.line(Emoji.CHECK, "Согласие на обработку данных сохранено.") + "\n\n"
            + Html.line(Emoji.LINK, "Привязать игровой аккаунт — /link");
    static final String ALREADY_GIVEN =
        Html.title(Emoji.SHIELD, "ОБРАБОТКА ДАННЫХ") + "\n\n"
            + Html.line(Emoji.CHECK, "Вы уже дали согласие на обработку данных.") + "\n\n"
            + Html.line(Emoji.BOOK, "Посмотреть свои данные — /mydata");
    static final String OUTDATED = "Кнопка устарела. Откройте /consent ещё раз.";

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
            + "Для привязки игрового аккаунта необходимо ваше согласие "
            + "на обработку данных.\n\n"
            + Html.subtitle(Emoji.BOOK, "КАКИЕ ДАННЫЕ МЫ ХРАНИМ?") + "\n\n"
            + Html.line(Emoji.TELEGRAM, "Ваш Telegram ID.") + "\n"
            + Html.line(Emoji.PLAYER, "Никнейм и UUID игрока Minecraft.") + "\n"
            + Html.line(Emoji.KEY, "Одноразовый код привязки до "
            + LinkCodes.LIFETIME.toMinutes() + " минут.") + "\n"
            + Html.line(Emoji.GLOBE,
            "Подтверждённые IP-адреса при использовании второго фактора.") + "\n\n"
            + Html.quote(
            "Вы можете в любой момент отозвать согласие "
                + "и удалить свои данные через /deletedata.") + "\n\n"
            + Emoji.BOOK.html() + " • "
            + Html.link("Политика обработки данных", POLICY_URL);

        InlineButton agree = new InlineButton(Emoji.CHECK, "Дать согласие", PREFIX + SEPARATOR + AGREE);

        return MainMenu.withBack(Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(agree)))),
            MenuSection.ACCOUNT);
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
        return CallbackResult.update(LinkCommand.prompt(GIVEN));
    }
}
