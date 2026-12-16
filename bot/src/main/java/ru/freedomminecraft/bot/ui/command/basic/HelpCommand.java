package ru.freedomminecraft.bot.ui.command.basic;

import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.ui.command.*;

import java.util.Optional;

public class HelpCommand implements Command {
    private final CommandRegistry registry;

    public HelpCommand(CommandRegistry registry){
        this.registry = registry;
    }

    @Override
    public String name(){
        return "help";
    }

    @Override
    public String description(){
        return "Список команд или справка по одной: help <команда>";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.BASIC;
    }

    @Override
    public Reply execute(CommandContext context) {
        String argument = context.argument();

        if (argument == null || argument.isBlank()) {
            return Reply.of(allCommands());
        }

        String commandName = CommandParser.normalizeName(argument);
        Optional<Command> found = registry.find(commandName);

        if (found.isPresent()) {
            Command command = found.get();

            return Reply.of(Html.title(Emoji.BOOK, "СПРАВКА ПО КОМАНДЕ") + "\n\n"
                + commandLine(command));
        }

        return Reply.of(
            Html.line(Emoji.THINKING, "Нет команды «" + commandName + "».")
                + "\n\n"
                + Html.line(Emoji.BOOK, "Все доступные команды — /help")
        );
    }

    private String allCommands() {
        StringBuilder text = new StringBuilder(
            Html.title(Emoji.BOOK, "КОМАНДЫ БОТА")
        );

        for (CommandGroup group : CommandGroup.values()) {
            StringBuilder lines = new StringBuilder();

            for (Command command : registry.all()) {
                if (command.group() == group) {
                    if (!lines.isEmpty()) {
                        lines.append("\n");
                    }

                    lines.append(commandLine(command));
                }
            }

            if (!lines.isEmpty()) {
                text.append("\n\n")
                    .append(groupTitle(group))
                    .append("\n\n")
                    .append(lines);
            }
        }

        text.append("\n\n")
            .append(Html.quote(
                "Чтобы узнать подробнее о команде, отправьте /help и её название. "
                    + "Например, /help link."
            ));

        return text.toString();
    }

    private String groupTitle(CommandGroup group) {
        return switch (group) {
            case BASIC -> Html.subtitle(Emoji.ROBOT, "ОСНОВНЫЕ КОМАНДЫ");
            case GUIDE -> Html.subtitle(Emoji.COMPASS, "ПУТЕВОДИТЕЛЬ");
            case OTHER -> Html.subtitle(Emoji.TOOLS, "ДРУГИЕ КОМАНДЫ");
        };
    }

    private String commandLine(Command command) {
        return "/" + Html.escape(command.name())
            + " — " + Html.escape(command.description());
    }
}
