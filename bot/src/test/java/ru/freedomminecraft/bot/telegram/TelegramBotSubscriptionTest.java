package ru.freedomminecraft.bot.telegram;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import ru.freedomminecraft.bot.ui.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.ui.command.CommandDispatcher;
import ru.freedomminecraft.bot.ui.command.CommandParser;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.news.command.SubscribeCommand;
import ru.freedomminecraft.bot.news.command.SubscriptionMenu;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.news.NewsCategory;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.news.subscription.InMemorySubscriptionRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class TelegramBotSubscriptionTest {
    private static final String BACK = "menu:section.MAIN";

    private final List<Object> sent = new ArrayList<>();
    private TelegramBot bot;

    @BeforeEach
    void setUp() {
        var subscriptions = new SubscriptionMenu(new InMemorySubscriptionRepository());
        var registry = new CommandRegistry();
        registry.register(new SubscribeCommand(subscriptions));

        var callbacks = new CallbackDispatcher();
        callbacks.register(new MainMenu(registry));
        callbacks.register(subscriptions);

        TelegramClient client = (TelegramClient) Proxy.newProxyInstance(
            TelegramClient.class.getClassLoader(), new Class<?>[] {TelegramClient.class},
            (proxy, method, args) -> {
                sent.add(args[0]);
                return null;
            });

        var commands = new CommandDispatcher(new CommandParser(), registry, new DialogSessions());
        bot = new TelegramBot(client, commands, callbacks, Optional.empty());
    }

    @ParameterizedTest
    @EnumSource(NewsCategory.class)
    void categoryToggleKeepsBackInMenu(NewsCategory category) {
        var panel = edit(null, "menu:subscribe").getReplyMarkup();
        var originalBack = panel.getKeyboard().getLast();
        assertEquals(BACK, originalBack.getFirst().getCallbackData());

        var enabled = edit(panel, "sub:" + category.name()).getReplyMarkup();
        assertEquals(originalBack, enabled.getKeyboard().getLast());
        assertEquals(category.displayName() + " · Вкл.", categoryLabel(enabled, category));

        var disabled = edit(enabled, "sub:" + category.name()).getReplyMarkup();
        assertEquals(originalBack, disabled.getKeyboard().getLast());
        assertEquals(category.displayName() + " · Выкл.", categoryLabel(disabled, category));
        assertEquals(NewsCategory.values().length + 1, disabled.getKeyboard().size());

        var main = edit(disabled, originalBack.getFirst().getCallbackData()).getReplyMarkup();
        assertEquals("menu:subscribe", main.getKeyboard().getFirst().getFirst().getCallbackData());
    }

    @ParameterizedTest
    @EnumSource(NewsCategory.class)
    void categoryToggleKeepsOnlyCategoriesAfterSubscribeCommand(NewsCategory category) {
        Message command = message(null);
        command.setText("/subscribe");
        var update = new Update();
        update.setMessage(command);
        bot.consume(update);
        var reply = assertInstanceOf(SendMessage.class, sent.getLast());
        var panel = assertInstanceOf(InlineKeyboardMarkup.class, reply.getReplyMarkup());

        var enabled = edit(panel, "sub:" + category.name()).getReplyMarkup();
        assertEquals(NewsCategory.values().length, enabled.getKeyboard().size());
        assertEquals(category.displayName() + " · Вкл.", categoryLabel(enabled, category));

        var disabled = edit(enabled, "sub:" + category.name()).getReplyMarkup();
        assertEquals(NewsCategory.values().length, disabled.getKeyboard().size());
        assertEquals(category.displayName() + " · Выкл.", categoryLabel(disabled, category));
    }

    @Test
    void categoryToggleWithoutOriginalKeyboardStillUpdatesCategories() {
        var updated = edit(null, "sub:EVENT").getReplyMarkup();

        assertEquals(NewsCategory.values().length, updated.getKeyboard().size());
        assertEquals("Ивенты · Вкл.", categoryLabel(updated, NewsCategory.EVENT));
    }

    @Test
    void toggleKeepsPremiumIconAndSendsPlainNotice() {
        var panel = edit(null, "menu:subscribe").getReplyMarkup();
        var updated = edit(panel, "sub:EVENT").getReplyMarkup();

        var notice = assertInstanceOf(AnswerCallbackQuery.class, sent.getFirst());
        assertEquals("Ивенты — уведомления включены.", notice.getText());
        assertEquals(Emoji.PARTY.id(), updated.getKeyboard().get(1).getFirst().getIconCustomEmojiId());
        assertEquals(Emoji.BACK.id(), updated.getKeyboard().getLast().getFirst().getIconCustomEmojiId());
    }

    @Test
    void staleCategoryButtonDoesNotEditMessage() {
        var panel = edit(null, "menu:subscribe").getReplyMarkup();
        press(panel, "sub:UNKNOWN");

        assertEquals(1, sent.size());
        assertInstanceOf(AnswerCallbackQuery.class, sent.getFirst());
    }

    private static String categoryLabel(InlineKeyboardMarkup panel, NewsCategory category) {
        return panel.getKeyboard().stream()
            .flatMap(List::stream)
            .filter(button -> ("sub:" + category.name()).equals(button.getCallbackData()))
            .findFirst()
            .orElseThrow()
            .getText();
    }

    private EditMessageText edit(InlineKeyboardMarkup panel, String data) {
        press(panel, data);
        return assertInstanceOf(EditMessageText.class, sent.getLast());
    }

    private void press(InlineKeyboardMarkup panel, String data) {
        sent.clear();
        Message message = message(panel);
        var query = new CallbackQuery();
        query.setId("query-1");
        query.setFrom(message.getFrom());
        query.setMessage(message);
        query.setData(data);
        var update = new Update();
        update.setCallbackQuery(query);
        bot.consume(update);
    }

    private static Message message(InlineKeyboardMarkup panel) {
        return Message.builder()
            .messageId(7)
            .chat(Chat.builder().id(42L).type("private").build())
            .from(User.builder().id(42L).firstName("Test").isBot(false).build())
            .replyMarkup(panel)
            .build();
    }
}
