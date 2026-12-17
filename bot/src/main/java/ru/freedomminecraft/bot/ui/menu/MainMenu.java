package ru.freedomminecraft.bot.ui.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;

public class MainMenu implements CallbackHandler{
    public static final String PREFIX = "menu";
    static final String SECTION = "section.";
    static final String BACK = "Назад";
    static final String OUTDATED = "Кнопка устарела. Откройте /menu ещё раз.";

    private final CommandRegistry registry;

    public MainMenu(CommandRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String prefix(){
        return PREFIX;
    }

    public Reply build() {
        return screen(MenuSection.MAIN);
    }

    Reply screen(MenuSection section) {
        List<List<InlineButton>> rows = new ArrayList<>();

        if (section == MenuSection.MAIN) {
            for (MenuSection inner : MenuSection.values()) {
                if (inner != MenuSection.MAIN && !commandsIn(inner).isEmpty()) {
                    rows.add(List.of(new InlineButton(
                        inner.emoji(),
                        inner.button(),
                        sectionData(inner)
                    )));
                }
            }
        }

        for (Command command : commandsIn(section)) {
            rows.add(List.of(new InlineButton(
                command.button().orElseThrow(),
                callbackData(command.name()),
                command.buttonEmoji()
            )));
        }

        if (section != MenuSection.MAIN) {
            rows.add(List.of(backTo(MenuSection.MAIN)));
        }

        if (rows.isEmpty()) {
            return Reply.of(section.title() + "\n\n"
                + Html.line(Emoji.WARNING, "Разделы пока недоступны.") + "\n"
                + Html.line(Emoji.BOOK, "Список команд — /help"));
        }

        return Reply.withKeyboard(
            section.title() + "\n\n" + sectionDescription(section),
            new InlineKeyboard(rows)
        );
    }

    private String sectionDescription(MenuSection section) {
        return switch (section) {
            case MAIN -> "Выберите интересующий вас раздел.";
            case GUIDE -> "Узнайте больше о мире FREEDOM, его игроках и команде сервера.";
            case ACCOUNT -> "Управляйте игровым аккаунтом и персональными данными.";
        };
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        String payload = context.payload();
        if (payload.startsWith(SECTION)) {
            Optional<MenuSection> section = MenuSection.find(payload.substring(SECTION.length()));
            if (section.isEmpty()) {
                return CallbackResult.notice(OUTDATED);
            }
            return CallbackResult.update(screen(section.get()));
        }
        Optional<Command> command = registry.find(payload);
        if (command.isEmpty() || command.get().button().isEmpty()) {
            return CallbackResult.notice(OUTDATED);
        }
        CommandContext commandContext = new CommandContext(context.chatId(), context.userId(), "");
        Reply answer = command.get().execute(commandContext);
        return CallbackResult.update(withBack(answer, command.get().section()));
    }

    private List<Command> commandsIn(MenuSection section) {
        List<Command> result = new ArrayList<>();
        for (Command command : registry.all()) {
            if (command.button().isPresent() && command.section() == section) {
                result.add(command);
            }
        }
        return result;
    }

    private static String sectionData(MenuSection section) {
        return PREFIX + SEPARATOR + SECTION + section.name();
    }

    private static InlineButton backTo(MenuSection section) {
        return new InlineButton(Emoji.BACK, BACK, sectionData(section));
    }

    public static Reply withBack(Reply answer, MenuSection section) {
        return withBack(answer, backTo(section));
    }

    public static Reply withBackToCommand(Reply answer, String command) {
        return withBack(answer, new InlineButton(Emoji.BACK, BACK, PREFIX + SEPARATOR + command));
    }

    private static Reply withBack(Reply answer, InlineButton back) {
        List<List<InlineButton>> rows = new ArrayList<>();
        if (answer.keyboard().isPresent()) {
            rows.addAll(answer.keyboard().get().rows());
        }
        if (rows.stream().flatMap(List::stream)
            .anyMatch(button -> back.callbackData().equals(button.callbackData()))) {
            return answer;
        }
        rows.add(List.of(back));
        return Reply.withKeyboard(answer.text(), new InlineKeyboard(rows));
    }
}
