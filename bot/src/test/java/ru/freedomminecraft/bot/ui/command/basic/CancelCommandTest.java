package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.testutil.RecordingDialog;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CancelCommandTest {
    private static final int MESSAGE_ID = 300;

    private DialogSessions dialogs;
    private CancelCommand cancel;
    private RecordingDialog step;

    @BeforeEach
    void setUp() {
        dialogs = new DialogSessions();
        cancel = new CancelCommand(dialogs);
        step = new RecordingDialog();
    }

    private CallbackResult press() {
        return cancel.handle(new CallbackContext(TestContext.CHAT_ID, TestContext.USER_ID, MESSAGE_ID, "dialog"));
    }

    @Test
    void commandCancelsDialog() {
        dialogs.moveTo(TestContext.USER_ID, step);

        Reply reply = cancel.execute(TestContext.of(""));

        assertEquals(CancelCommand.CANCELLED, reply.text());
        assertTrue(dialogs.current(TestContext.USER_ID).isEmpty());
        assertTrue(step.isCancelled());
    }

    @Test
    void commandWithoutDialogSaysNothingToCancel() {
        assertEquals(CancelCommand.NOTHING_TO_CANCEL, cancel.execute(TestContext.of("")).text());
    }

    @Test
    void buttonCancelsDialogAndRemovesButtons() {
        dialogs.moveTo(TestContext.USER_ID, step);

        Reply update = press().update().orElseThrow();

        assertEquals(CancelCommand.CANCELLED, update.text());
        assertTrue(update.keyboard().isEmpty());
        assertTrue(step.isCancelled());
    }

    @Test
    void buttonWithoutDialogSaysNothingToCancel() {
        assertEquals(CancelCommand.NOTHING_TO_CANCEL, press().update().orElseThrow().text());
    }

    @Test
    void buttonLeadsToThisHandler() {
        assertTrue(CancelCommand.cancelButton().callbackData().startsWith(cancel.prefix() + CallbackHandler.SEPARATOR));
    }

    @Test
    void cancelButtonHasPremiumEmoji() {
        var button = CancelCommand.cancelButton();

        assertEquals(Emoji.CROSS, button.emoji().orElseThrow());
        assertEquals("Отмена", button.text());
    }
}
