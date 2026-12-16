package ru.freedomminecraft.bot.link.command;

import java.util.ArrayList;
import java.util.List;

import ru.freedomminecraft.bot.ui.reply.MessageSender;
import ru.freedomminecraft.bot.ui.reply.Reply;

/** Отправитель для тестов: ничего не шлёт, только запоминает. */
class RecordingSender implements MessageSender {
    record Sent(long chatId, Reply reply) {}

    final List<Sent> sent = new ArrayList<>();

    @Override
    public void send(long chatId, Reply reply) {
        sent.add(new Sent(chatId, reply));
    }
}
