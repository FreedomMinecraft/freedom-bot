package ru.freedomminecraft.bot.ui.command;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.basic.PingCommand;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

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
        registry.register(new PingCommand());
        registry.register(new EchoCommand());
        registry.register(new BrokenCommand());
        registry.register(new WhoAmICommand());
        dialogs = new DialogSessions();
        dispatcher = new CommandDispatcher(new CommandParser(), registry, dialogs);
    }

    @Test
    void executesKnownCommand(){
        assertEquals(
            Optional.of(new PingCommand().execute(TestContext.of(""))),
            dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/ping")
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

        assertTrue(answer.contains("Не знаю команду /ogogo"));
        assertTrue(answer.contains("/help"));
    }

    @Test
    void escapesUnknownCommandName() {
        String answer = dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/<b>").orElseThrow().text();

        assertTrue(answer.contains("Не знаю команду /&lt;b&gt;"));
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

        assertTrue(answer.contains("Не получилось выполнить /broken"));
    }

    @Test
    void worksAfterBrokenCommand(){
        dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/broken");
        assertEquals(
            Optional.of(new PingCommand().execute(TestContext.of(""))),
            dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/ping")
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
            Optional.of(new PingCommand().execute(TestContext.of(""))),
            dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "/ping")
        );
        assertTrue(dialogs.current(TestContext.USER_ID).isPresent());
    }

    @Test
    void brokenDialogStepRepliesWithError() {
        dialogs.moveTo(TestContext.USER_ID, context -> {
            throw new IllegalStateException("шаг сломался");
        });

        String answer = dispatcher.dispatch(TestContext.CHAT_ID, TestContext.USER_ID, "привет").orElseThrow().text();

        assertTrue(answer.contains("/cancel"));
    }
}
