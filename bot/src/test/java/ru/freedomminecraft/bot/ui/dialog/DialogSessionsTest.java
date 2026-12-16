package ru.freedomminecraft.bot.ui.dialog;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.testutil.RecordingDialog;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialogSessionsTest {
    private static final long ALICE = 1L;
    private static final long BOB = 2L;

    private DialogSessions dialogs;

    @BeforeEach
    void setUp() {
        dialogs = new DialogSessions();
    }

    @Test
    void noStepByDefault() {
        assertTrue(dialogs.current(ALICE).isEmpty());
    }

    @Test
    void moveToSetsCurrentStep() {
        RecordingDialog step = new RecordingDialog();

        dialogs.moveTo(ALICE, step);

        assertEquals(Optional.of(step), dialogs.current(ALICE));
    }

    @Test
    void moveToReplacesStepWithoutCancellingIt() {
        RecordingDialog first = new RecordingDialog();
        RecordingDialog second = new RecordingDialog();
        dialogs.moveTo(ALICE, first);

        dialogs.moveTo(ALICE, second);

        assertEquals(Optional.of(second), dialogs.current(ALICE));
        assertFalse(first.isCancelled());
    }

    @Test
    void finishForgetsStepWithoutCancellingIt() {
        RecordingDialog step = new RecordingDialog();
        dialogs.moveTo(ALICE, step);

        dialogs.finish(ALICE);

        assertTrue(dialogs.current(ALICE).isEmpty());
        assertFalse(step.isCancelled());
    }

    @Test
    void cancelForgetsStepAndLetsItCleanUp() {
        RecordingDialog step = new RecordingDialog();
        dialogs.moveTo(ALICE, step);

        assertTrue(dialogs.cancel(ALICE));

        assertTrue(dialogs.current(ALICE).isEmpty());
        assertTrue(step.isCancelled());
    }

    @Test
    void cancelWithoutDialogReturnsFalse() {
        assertFalse(dialogs.cancel(ALICE));
    }

    @Test
    void usersDoNotAffectEachOther() {
        RecordingDialog step = new RecordingDialog();
        dialogs.moveTo(ALICE, step);

        dialogs.cancel(BOB);

        assertEquals(Optional.of(step), dialogs.current(ALICE));
        assertTrue(dialogs.current(BOB).isEmpty());
    }
}
