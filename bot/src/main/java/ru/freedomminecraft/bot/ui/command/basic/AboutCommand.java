package ru.freedomminecraft.bot.ui.command.basic;

import java.util.Optional;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class AboutCommand implements Command {
    @Override
    public String name(){
        return "about";
    }

    @Override
    public String description(){
        return "Что умеет бот";
    }

    @Override
    public CommandGroup group () {
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context) {
        String text = Html.title(Emoji.ROBOT, "FREEDOM BOT") + "\n\n"
            + "Официальный Telegram-бот Minecraft-сервера "
            + Html.bold("FREEDOM") + ".\n\n"

            + Html.subtitle(Emoji.STAR, "ВОЗМОЖНОСТИ БОТА") + "\n\n"
            + Html.line(Emoji.COMPASS, "Путеводитель по серверу, расам и кланам.") + "\n"
            + Html.line(Emoji.LINK, "Привязка игрового аккаунта к Telegram.") + "\n"
            + Html.line(Emoji.SHIELD, "Подтверждение входа с нового IP-адреса.") + "\n"
            + Html.line(Emoji.BELL, "Настройка персональных уведомлений.") + "\n"
            + Html.line(Emoji.MEGAPHONE, "Новости, ивенты и розыгрыши.") + "\n\n"

            + Html.subtitle(Emoji.GAMEPAD, "ИНФОРМАЦИЯ О СЕРВЕРЕ") + "\n\n"
            + Html.line(Emoji.FLAG, "IP: ") + Html.code("freedom.servop.ru") + "\n"
            + Html.field(Emoji.GAMEPAD, "Версия", "26.3") + "\n"
            + Html.line(Emoji.GLOBE, "Сайт: ")
            + Html.link("freedom-minecraft.ru", "https://freedom-minecraft.ru/") + "\n\n"

            + Html.line(Emoji.BOOK, "Все доступные команды — /help");

        return Reply.of(text);
    }

    @Override
    public Optional<String> button() {
        return Optional.of("О боте");
    }

    @Override
    public Optional<Emoji> buttonEmoji() {
        return Optional.of(Emoji.ROBOT);
    }
}
