package ru.freedomminecraft.bot.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import ru.freedomminecraft.bot.ui.reply.MessageSender;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class TelegramMessageSender implements MessageSender {
    private static final Logger log =
        LoggerFactory.getLogger(TelegramMessageSender.class);

    private final TelegramClient client;

    public TelegramMessageSender(TelegramClient client) {
        this.client = client;
    }

    @Override
    public void send(long chatId, Reply reply) {
        try {
            client.execute(ReplyConverter.toSendMessage(chatId, reply));
        } catch (TelegramApiException e) {
            log.warn("Не удалось отправить сообщение в чат {}: {}",
                chatId, e.getMessage());
        }
    }

    public void sendOrThrow(long chatId, Reply reply) {
        try {
            client.execute(ReplyConverter.toSendMessage(chatId, reply));
        } catch (TelegramApiException e) {
            throw new IllegalStateException(
                "Не удалось отправить запрос входа", e);
        }
    }
}
