package ru.freedomminecraft.bot.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ru.freedomminecraft.bot.callback.CallbackContext;
import ru.freedomminecraft.bot.callback.CallbackHandler;
import ru.freedomminecraft.bot.callback.CallbackResult;
import ru.freedomminecraft.bot.command.Command;
import ru.freedomminecraft.bot.command.CommandContext;
import ru.freedomminecraft.bot.command.CommandRegistry;
import ru.freedomminecraft.bot.format.Emoji;
import ru.freedomminecraft.bot.format.Html;
import ru.freedomminecraft.bot.reply.InlineButton;
import ru.freedomminecraft.bot.reply.InlineKeyboard;
import ru.freedomminecraft.bot.reply.Reply;


public class MainMenu implements CallbackHandler{
    public static final String PREFIX = "menu";
    static final String TITLE = Html.title(Emoji.COMPASS, "ГЛАВНОЕ МЕНЮ");
    static final String OUTDATED = "Кнопка устарела. Откройте /menu еще раз.";

    private final CommandRegistry registry;

    public MainMenu(CommandRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String prefix(){
        return PREFIX;
    }

    public Reply build() {
        List<List<InlineButton>> rows = new ArrayList<>();
        for (Command command : registry.all()) {
            if (command.button().isPresent()) {
                rows.add(List.of(new InlineButton(command.button().get(), callbackData(command.name()))));
            }
        }
        if (rows.isEmpty()) {
            return Reply.of(TITLE + "\n\nКнопок пока нет. Все команды — /help");
        }
        return Reply.withKeyboard(TITLE + "\n\nВыберите, что открыть:", new InlineKeyboard(rows));
    }

    @Override
    public CallbackResult handle(CallbackContext context){
        Optional<Command> command = registry.find(context.payload());
        if (command.isEmpty() || command.get().button().isEmpty()){
            return CallbackResult.notice(OUTDATED);
        }
        CommandContext commandContext = new CommandContext(context.chatId(), context.userId(), "");
        return CallbackResult.update(command.get().execute(commandContext));
    }
}
