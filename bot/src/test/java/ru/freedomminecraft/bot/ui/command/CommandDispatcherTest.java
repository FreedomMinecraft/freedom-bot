package ru.freedomminecraft.bot.ui.command;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.command.basic.AuthorCommand;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.Reply;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CommandDispatcherTest {
    private CommandDispatcher dispatcher;
    private DialogSessions dialogs;

    private static class EchoCommand implements Command {
        @Override
        public String name() {
            return "echo";
        }

        @Override
        public String description() {
            return "Повторяет аргумент";
        }

        @Override
        public Reply execute(CommandContext context) {
            return Reply.of(context.argument());
        }
    }

    private static class BrokenCommand implements Command {
        @Override
        public String name(){
            return "broken";
        }

        @Override
        public String description(){
            return "всегда падает с ошибкой";
        }

        @Override
        public Reply execute(CommandContext context){
            throw new IllegalStateException("команда сломалась");
        }
    }

    private static class WhoAmICommand implements Command {
        @Override
        public String name() {
            return "whoami";
        }

        @Override
        public String description() {
            return "Показывает, из какого чата и от кого пришла команда";
        }

        @Override
        public Reply execute(CommandContext context) {
            return Reply.of(context.chatId() + " " + context.userId());
        }
    }

    @BeforeEach
    void setUp() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(new AuthorCommand());
        registry.register(new EchoCommand());
        registry.register(new BrokenCommand());
        registry.register(new WhoAmICommand());
        dialogs = new DialogSessions();
        dispatcher = new CommandDispatcher(new CommandParser(), registry, dialogs);
    }

    @Test
    void executesKnownCommand(){
        assertEquals(
            Optional.of(new AuthorCommand().execute(TestContext.of(""))),
            dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/author")
        );
    }

    @Test
    void passedArgumentToCommand() {
        assertEquals(Optional.of(Reply.of("всем привет")), dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/echo всем привет"));
    }

    @Test
    void passesChatAndUserToCommand() {
        assertEquals(Optional.of(Reply.of("42 7")), dispatcher.dispatch(42, 7, "/whoami"));
    }

    @Test
    void repliesToUnknownCommand() {
        String answer = dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/ogogo").orElseThrow().text();

        assertTrue(answer.startsWith(Html.title(Emoji.THINKING, "КОМАНДА НЕ НАЙДЕНА")));
        assertTrue(answer.contains("<b>/ogogo</b>"));
        assertTrue(answer.contains("/menu"));
        assertTrue(answer.contains("/help"));
    }

    @Test
    void escapesUnknownCommandName() {
        String answer = dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/<b>").orElseThrow().text();

        assertTrue(answer.contains("<b>/&lt;b&gt;</b>"));
    }

    @Test
    void ignoresPlainText() {
        assertTrue(dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "привет").isEmpty());
    }

    @Test
    void brokenCommandDoesNotThrow(){
        assertDoesNotThrow(() -> dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/broken"));
    }

    @Test
    void repliesWithErrorWhenCommandFails() {
        String answer = dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/broken").orElseThrow().text();

        assertTrue(answer.startsWith(Html.title(Emoji.TOOLS, "ОШИБКА ВЫПОЛНЕНИЯ КОМАНДЫ")));
        assertTrue(answer.contains("<b>/broken</b>"));
        assertFalse(answer.contains("команда сломалась"));
    }

    @Test
    void worksAfterBrokenCommand(){
        dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/broken");
        assertEquals(
            Optional.of(new AuthorCommand().execute(TestContext.of(""))),
            dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/author")
        );
    }

    @Test
    void plainTextGoesToDialogStep() {
        dialogs.moveTo(TestContext.USER_ID, context -> Reply.of("шаг: " + context.argument()));

        assertEquals(Optional.of(Reply.of("шаг: привет")), dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "привет"));
    }

    @Test
    void commandsWorkDuringDialog() {
        dialogs.moveTo(TestContext.USER_ID, context -> Reply.of("шаг"));

        assertEquals(
            Optional.of(new AuthorCommand().execute(TestContext.of(""))),
            dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/author")
        );
        assertTrue(dialogs.current(TestContext.USER_ID).isPresent());
    }

    @Test
    void brokenDialogStepRepliesWithError() {
        dialogs.moveTo(TestContext.USER_ID, context -> {
            throw new IllegalStateException("шаг сломался");
        });

        String answer = dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "привет").orElseThrow().text();

        assertTrue(answer.startsWith(Html.title(Emoji.TOOLS, "ОШИБКА В ДИАЛОГЕ")));
        assertTrue(answer.contains("/cancel"));
        assertFalse(answer.contains("шаг сломался"));
        assertTrue(dialogs.current(TestContext.USER_ID).isPresent());
    }
    @Test
    void longCommandIsShortenedWithoutSplittingEmoji() {
        String name = "a".repeat(63) + "🎮" + "b".repeat(4000);
        String answer = dispatcher.dispatch(1, 1, "/" + name).orElseThrow().text();

        assertTrue(answer.contains("🎮…</b>"));
        assertTrue(answer.length() < 1000);
        assertTrue(answer.contains("/help"));
    }
}
