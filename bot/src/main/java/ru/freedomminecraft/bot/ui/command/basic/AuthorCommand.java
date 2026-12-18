package ru.freedomminecraft.bot.ui.command.basic;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.Reply;

public class AuthorCommand implements Command {
    @Override
    public String name() { return "author"; }

    @Override
    public String description() { return "Информация об авторах бота";}

    @Override
    public Reply execute(CommandContext context) {
        String text = Html.title(Emoji.STAR, "АВТОРЫ БОТА") + "\n\n"
            + Html.subtitle(Emoji.PLAYER, "a_yukio") + "\n"
            + Html.subtitle(Emoji.PLAYER, "ivyxide");

        return Reply.of(text);
    }
}
