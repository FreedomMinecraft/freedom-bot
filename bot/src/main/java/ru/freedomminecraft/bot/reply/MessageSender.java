package ru.freedomminecraft.bot.reply;

/** Отправить сообщение пользователю по инициативе бота, а не ответ на его команду */
public interface MessageSender {
    void send(long chatId, Reply reply);
}
