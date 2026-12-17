package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.command.basic.HelpCommand;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.guide.serverinfo.Chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ChatsCommandTest {
    private final ChatsCommand chats = new ChatsCommand(List.of(
        new Chat("Общий чат", "Общение игроков", "https://t.me/example_chat"),
        new Chat("Торговля", "Покупка и продажа", "https://t.me/example_trade")));

    @Test
    void nameIsChats(){
        assertEquals("chats", chats.name());
    }

    @Test
    void showsNameAndDescription(){
        String answer = chats.execute(TestContext.of("")).text();

        assertTrue(answer.contains(Html.link("Общий чат", "https://t.me/example_chat") + " — Общение игроков"));
    }

    @Test
    void showsLinkOfEveryChat(){
        String answer = chats.execute(TestContext.of("")).text();

        assertTrue(answer.contains("https://t.me/example_chat"));
        assertTrue(answer.contains("https://t.me/example_trade"));
    }

    @Test
    void escapesLinks(){
        ChatsCommand withAmpersand = new ChatsCommand(List.of(
            new Chat("Чат", "Общение", "https://example.com/?a=1&b=2")));

        String answer = withAmpersand.execute(TestContext.of("")).text();

        assertTrue(answer.contains("https://example.com/?a=1&amp;b=2"));
    }

    @Test
    void selectsPlatformByHostAndEscapesChatText() {
        var command = new ChatsCommand(List.of(
            new Chat("Чат <1>", "Вопросы & ответы", "https://T.ME/example"),
            new Chat("Тикеты", "", "https://discord.gg/example"),
            new Chat("Группа", "", "https://vk.ru/example"),
            new Chat("Видео", "", "https://www.youtube.com/@example"),
            new Chat("Другое", "", "https://t.me.example.com/test")));

        String answer = command.execute(TestContext.of("")).text();
        assertTrue(answer.contains(Emoji.TELEGRAM.html() + " • " + Html.link("Чат <1>", "https://T.ME/example")
            + " — Вопросы &amp; ответы"));
        assertTrue(answer.contains(Emoji.DISCORD.html() + " • " + Html.link("Тикеты", "https://discord.gg/example")));
        assertTrue(answer.contains(Emoji.VK.html() + " • " + Html.link("Группа", "https://vk.ru/example")));
        assertTrue(answer.contains(Emoji.YOUTUBE.html() + " • " + Html.link("Видео", "https://www.youtube.com/@example")));
        assertTrue(answer.contains(Emoji.LINK.html() + " • " + Html.link("Другое", "https://t.me.example.com/test")));
    }

    @Test
    void emptyListSaysSo(){
        ChatsCommand empty = new ChatsCommand(List.of());

        String answer = empty.execute(TestContext.of("")).text();

        assertTrue(answer.contains("пуст"));
    }

    @Test
    void appearsInHelpAutomatically(){
        CommandRegistry registry = new CommandRegistry();
        registry.register(new HelpCommand(registry));
        registry.register(chats);

        String helpAnswer = registry.find("help").get().execute(TestContext.of("")).text();

        assertTrue(helpAnswer.contains("/chats — Чаты и каналы сервера"));
    }
}
