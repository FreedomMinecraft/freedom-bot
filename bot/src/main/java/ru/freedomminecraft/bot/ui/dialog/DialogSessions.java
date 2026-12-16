package ru.freedomminecraft.bot.ui.dialog;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class DialogSessions {
    private final Map<Long, Dialog> steps = new HashMap<>();

    /** Перевести пользователя на шаг. */
    public synchronized void moveTo(long userId, Dialog step) {
        steps.put(userId, Objects.requireNonNull(step, "Не задан шаг диалога"));
    }

    /** Шаг, на котором сейчас пользователь */
    public synchronized Optional<Dialog> current(long userId) {
        return Optional.ofNullable(steps.get(userId));
    }

    /** Диалог закончился успешно */
    public synchronized void finish(long userId) {
        steps.remove(userId);
    }

    /**
     * Отменить диалог: забыть шаг и дать ему убрать за собой.
     *
     * @return {@code true}, если было что отменять
     */
    public synchronized boolean cancel(long userId) {
        Dialog step = steps.remove(userId);
        if (step == null) {
            return false;
        }
        step.onCancel(userId);
        return true;
    }
}
