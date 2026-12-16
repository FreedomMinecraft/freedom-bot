package ru.freedomminecraft.bot.link.command;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.login.LoginConfirmation;
import ru.freedomminecraft.bot.ui.format.Emoji;

public class MeCommand implements Command, CallbackHandler {
    static final String PREFIX = "me";
    static final String ASK = "unlink";
    static final String YES = "unlink-yes";
    static final String NO = "unlink-no";

    static final String NOT_LINKED = "Игровой аккаунт не привязан.\nПривязать: /link";
    static final String UNLINKED = "Аккаунт отвязан. Привязать снова: /link";
    static final String OUTDATED = "Кнопка устарела. Откройте /me еще раз.";

    /** Дата привязки по МСК */
    private static final DateTimeFormatter DATE =
        DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.of("Europe/Moscow"));

    private final LinkRepository links;
    private final LoginConfirmation login;

    public MeCommand(LinkRepository links, LoginConfirmation login) {
        this.links = links;
        this.login = login;
    }

    @Override
    public String name() {
        return "me";
    }

    @Override
    public String description() {
        return "Мой игровой аккаунт";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Optional<String> button() {
        return Optional.of("Игровой аккаунт");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.GAMEPAD);
    }

    @Override
    public MenuSection section() {
        return MenuSection.ACCOUNT;
    }

    @Override
    public Reply execute(CommandContext context) {
        return card(context.userId());
    }

    private Reply card(long userId) {
        Optional<AccountLink> link = links.findByUser(userId);
        if (link.isEmpty()) {
            return Reply.of(NOT_LINKED);
        }
        InlineButton unlink = new InlineButton("Отвязать", callbackData(ASK));
        return Reply.withKeyboard(profile(link.get()), new InlineKeyboard(List.of(List.of(unlink))));
    }

    static String profile(AccountLink link) {
        return Html.title(Emoji.GAMEPAD, "ИГРОВОЙ АККАУНТ") + "\n\n"
            + Html.BULLET + "Ник: " + Html.bold(link.nick()) + "\n"
            + Html.BULLET + "Привязан: " + DATE.format(link.linkedAt());
    }

    static String question(String nick) {
        return "Отвязать Telegram от аккаунта " + Html.bold(nick) + "?\n\n"
            + "Уведомления и функции, связанные с аккаунтом, перестанут работать. "
            + "Подтверждённые IP и запрос входа будут удалены. "
            + "Привязать снова можно через /link.";
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        long userId = context.userId();
        return switch (context.payload()) {
            case ASK -> askConfirmation(userId);
            case YES -> CallbackResult.update(Reply.of(login.unlink(userId) ? UNLINKED : NOT_LINKED));
            case NO -> CallbackResult.update(card(userId));
            default -> CallbackResult.notice(OUTDATED);
        };
    }

    private CallbackResult askConfirmation(long userId) {
        Optional<AccountLink> link = links.findByUser(userId);
        if (link.isEmpty()) {
            return CallbackResult.update(Reply.of(NOT_LINKED));
        }
        InlineButton yes = new InlineButton("✅ Да, отвязать", callbackData(YES));
        InlineButton no = new InlineButton("Отмена", callbackData(NO));
        return CallbackResult.update(Reply.withKeyboard(question(link.get().nick()),
            new InlineKeyboard(List.of(List.of(yes, no)))));
    }
}
