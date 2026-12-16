package ru.freedomminecraft.bot.ui.command;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public record CommandHint(String command, String description) {
    static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_]{1,32}");
    static final int MAX_DESCRIPTION = 256;
    static final int MAX_COMMANDS = 100;

    public static List<CommandHint> from(CommandRegistry registry) {
        List<CommandHint> hints = new ArrayList<>();
        for (Command command : registry.all()) {
            String description = command.description().strip();
            if (!VALID_NAME.matcher(command.name()).matches() || description.isEmpty()) {
                continue;
            }
            if (description.length() > MAX_DESCRIPTION) {
                description = description.substring(0, MAX_DESCRIPTION);
            }
            hints.add(new CommandHint(command.name(), description));
            if (hints.size() == MAX_COMMANDS) {
                break;
            }
        }
        return hints;
    }
}
