package ru.freedomminecraft.bot.ui.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.command.basic.AuthorCommand;
import ru.freedomminecraft.bot.news.command.SubscribeCommand;
import ru.freedomminecraft.bot.news.NewsCategory;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.news.subscription.InMemorySubscriptionRepository;
import ru.freedomminecraft.bot.news.command.SubscriptionMenu;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.format.Emoji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MainMenuTest {
    private CommandRegistry registry;
    private MainMenu menu;

    @BeforeEach
    void setUp() {
        registry = new CommandRegistry();
        menu = new MainMenu(registry);
    }

    private static Command commandWithButton(String name, String label) {
        return commandWithButton(name, label, MenuSection.MAIN);
    }

    private static Command commandWithButton(String name, String label, MenuSection section) {
        return new Command() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return "Тестовая команда";
            }

            @Override
            public Reply execute(CommandContext context) {
                return Reply.of(name + " для " + context.userId());
            }

            @Override
            public Optional<String> button() {
                return Optional.of(label);
            }

            @Override
            public MenuSection section() {
                return section;
            }
        };
    }

    private List<InlineButton> buttons() {
        List<InlineButton> buttons = new ArrayList<>();
        for (List<InlineButton> row : menu.build().keyboard().orElseThrow().rows()) {
            buttons.addAll(row);
        }
        return buttons;
    }

    private CallbackResult press(String payload){
        return menu.handle(new CallbackContext(100L, 200L, 300, payload));
    }

    private static List<List<InlineButton>> rowsOf(CallbackResult result) {
        return result.update().orElseThrow().keyboard().orElseThrow().rows();
    }

    private static InlineButton lastButton(CallbackResult result) {
        List<List<InlineButton>> rows = rowsOf(result);
        return rows.get(rows.size() - 1).get(0);
    }

    @Test
    void newCommandAppearsInMenuAutomatically() {
        registry.register(commandWithButton("fly", "Полететь"));

        List<InlineButton> buttons = buttons();

        assertEquals(1, buttons.size());
        assertEquals("Полететь", buttons.get(0).text());
        assertEquals("menu:fly", buttons.get(0).callbackData());
    }

    @Test
    void commandWithoutButtonIsNotInMenu() {
        registry.register(new AuthorCommand());
        registry.register(commandWithButton("fly", "Полететь"));

        assertEquals(1, buttons().size());
    }

    @Test
    void buttonsGoInRegistrationOrder() {
        registry.register(commandWithButton("fly", "Полететь"));
        registry.register(commandWithButton("swim", "Поплыть"));

        List<InlineButton> buttons = buttons();

        assertEquals("menu:fly", buttons.get(0).callbackData());
        assertEquals("menu:swim", buttons.get(1).callbackData());
    }

    @Test
    void menuWithoutButtonsPointsToHelp() {
        registry.register(new AuthorCommand());

        Reply reply = menu.build();

        assertTrue(reply.keyboard().isEmpty());
        assertTrue(reply.text().contains("/help"));
    }

    @Test
    void prefixIsMenu() {
        assertEquals("menu", menu.prefix());
    }

    @Test
    void buttonRunsSameCommandAsSlashCommand() {
        Command fly = commandWithButton("fly", "Полететь");
        registry.register(fly);

        CallbackResult result = press("fly");

        String bySlash = fly.execute(new CommandContext(100L, 200L, "")).text();
        assertEquals(bySlash, result.update().orElseThrow().text());
    }

    @Test
    void commandGetsUserWhoPressedButton() {
        registry.register(commandWithButton("fly", "Полететь"));

        CallbackResult result = press("fly");

        assertEquals("fly для 200", result.update().orElseThrow().text());
    }

    @Test
    void unknownCommandIsOutdated() {
        CallbackResult result = press("nope");

        assertEquals(MainMenu.OUTDATED, result.notice().orElseThrow());
        assertTrue(result.update().isEmpty());
    }

    @Test
    void commandWithoutButtonCannotBePressed() {
        registry.register(new AuthorCommand());

        CallbackResult result = press("author");

        assertEquals(MainMenu.OUTDATED, result.notice().orElseThrow());
    }

    @Test
    void menuButtonWorksThroughCallbackDispatcher() {
        registry.register(commandWithButton("fly", "Полететь"));
        CallbackDispatcher callbacks = new CallbackDispatcher();
        callbacks.register(menu);
        String data = buttons().get(0).callbackData();

        CallbackResult result = callbacks.dispatch(100L, 200L, 300, data);

        assertEquals("fly для 200", result.update().orElseThrow().text());
    }

    @Test
    void sectionCommandIsNotOnMainScreen() {
        registry.register(commandWithButton("fly", "Полететь", MenuSection.GUIDE));

        List<InlineButton> buttons = buttons();

        assertEquals(1, buttons.size());
        assertEquals(MenuSection.GUIDE.button(), buttons.get(0).text());
        assertEquals("menu:section.GUIDE", buttons.get(0).callbackData());
    }

    @Test
    void emptySectionIsHidden() {
        registry.register(commandWithButton("fly", "Полететь"));

        List<InlineButton> buttons = buttons();

        assertEquals(1, buttons.size());
        assertEquals("menu:fly", buttons.get(0).callbackData());
    }

    @Test
    void sectionsGoBeforeMainCommands() {
        registry.register(commandWithButton("fly", "Полететь"));
        registry.register(commandWithButton("swim", "Поплыть", MenuSection.GUIDE));

        List<InlineButton> buttons = buttons();

        assertEquals("menu:section.GUIDE", buttons.get(0).callbackData());
        assertEquals("menu:fly", buttons.get(1).callbackData());
    }

    @Test
    void sectionScreenShowsItsCommandsAndBack() {
        registry.register(commandWithButton("fly", "Полететь", MenuSection.GUIDE));

        CallbackResult result = press("section.GUIDE");

        List<List<InlineButton>> rows = rowsOf(result);
        assertEquals(2, rows.size());
        assertEquals("menu:fly", rows.get(0).get(0).callbackData());
        assertEquals(MainMenu.BACK, rows.get(1).get(0).text());
        assertEquals("menu:section.MAIN", rows.get(1).get(0).callbackData());
        assertTrue(result.update().orElseThrow().text().contains("ПУТЕВОДИТЕЛЬ"));
    }

    @Test
    void backToMainShowsMainMenu() {
        registry.register(commandWithButton("fly", "Полететь", MenuSection.GUIDE));

        CallbackResult result = press("section.MAIN");

        assertEquals(menu.build(), result.update().orElseThrow());
    }

    @Test
    void commandAnswerHasBackToItsSection() {
        registry.register(commandWithButton("fly", "Полететь", MenuSection.GUIDE));

        CallbackResult result = press("fly");

        assertEquals(MainMenu.BACK, lastButton(result).text());
        assertEquals("menu:section.GUIDE", lastButton(result).callbackData());
    }

    @Test
    void commandKeyboardIsKeptAndBackIsAdded() {
        SubscriptionMenu subscriptions = new SubscriptionMenu(new InMemorySubscriptionRepository());
        registry.register(new SubscribeCommand(subscriptions));

        CallbackResult result = press("subscribe");

        List<List<InlineButton>> rows = rowsOf(result);
        assertEquals(NewsCategory.values().length + 1, rows.size());
        assertEquals("sub:IMPORTANT", rows.get(0).get(0).callbackData());
        assertEquals("menu:section.MAIN", lastButton(result).callbackData());
    }

    @Test
    void unknownSectionIsOutdated() {
        CallbackResult result = press("section.NOPE");

        assertEquals(MainMenu.OUTDATED, result.notice().orElseThrow());
    }

    @Test
    void sectionButtonHasPremiumEmoji() {
        registry.register(commandWithButton("fly", "Полететь", MenuSection.GUIDE));

        InlineButton button = buttons().getFirst();

        assertEquals("Путеводитель", button.text());
        assertEquals(Emoji.BOOK, button.emoji().orElseThrow());
    }

    @Test
    void commandButtonHasPremiumEmoji() {
        SubscriptionMenu subscriptions =
            new SubscriptionMenu(new InMemorySubscriptionRepository());

        registry.register(new SubscribeCommand(subscriptions));

        InlineButton button = buttons().getFirst();

        assertEquals("Подписки", button.text());
        assertEquals(Emoji.BELL, button.emoji().orElseThrow());
        assertEquals("menu:subscribe", button.callbackData());
    }

    @Test
    void commandWithoutEmojiStillAppearsInMenu() {
        registry.register(commandWithButton("fly", "Полететь"));

        InlineButton button = buttons().getFirst();

        assertEquals("Полететь", button.text());
        assertTrue(button.emoji().isEmpty());
    }

    @Test
    void backButtonHasPremiumEmoji() {
        registry.register(commandWithButton("fly", "Полететь", MenuSection.GUIDE));

        InlineButton back = lastButton(press("section.GUIDE"));

        assertEquals("Назад", back.text());
        assertEquals(Emoji.BACK, back.emoji().orElseThrow());
        assertEquals("menu:section.MAIN", back.callbackData());
    }

    @Test
    void accountSectionHasOwnDescription() {
        registry.register(commandWithButton("profile", "Профиль", MenuSection.ACCOUNT));

        CallbackResult result = press("section.ACCOUNT");

        String text = result.update().orElseThrow().text();

        assertTrue(text.contains("МОЙ АККАУНТ"));
        assertTrue(text.contains("персональными данными"));
    }
}
