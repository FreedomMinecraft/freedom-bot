package ru.freedomminecraft.bot.ui.command.basic;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.SystemMessages;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.menu.MainMenu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class HelpCommandTest {
    private CommandRegistry registry;
    private HelpCommand help;

    @BeforeEach
    void setUp(){
        registry = new CommandRegistry();
        help = new HelpCommand(registry);
        registry.register(help);
    }

    @Test
    void nameIsHelp(){
        assertEquals("help", help.name());
    }

    @Test
    void newCommandAppearsInHelpAutomatically(){
        registry.register(new AuthorCommand());

        String answer = help.execute(TestContext.of("")).text();

        assertTrue(answer.contains("/author"));
        assertTrue(answer.contains("Информация об авторах бота"));
    }

    @Test
    void nullArgumentWorksLikeEmpty(){
        registry.register(new AuthorCommand());

        assertEquals(help.execute(TestContext.of("")).text(), help.execute(TestContext.of(null)).text());
    }

    @Test
    void showsHelpForOneCommand(){
        registry.register(new AuthorCommand());

        String answer = help.execute(TestContext.of("author")).text();

        assertTrue(answer.contains("СПРАВКА ПО КОМАНДЕ"));
        assertTrue(answer.contains("/author — Информация об авторах бота"));
    }

    @Test
    void ignoresSpacesAroundCommandName(){
        registry.register(new AuthorCommand());

        assertEquals(help.execute(TestContext.of("author")).text(), help.execute(TestContext.of(" author ")).text());
    }

    @Test
    void reportsUnknownCommand(){
        String answer = help.execute(TestContext.of("fly")).text();

        assertTrue(answer.contains("<b>/fly</b>"));
    }

    @Test
    void acceptsCommandNameWithSlash() {
        registry.register(new AuthorCommand());

        assertEquals(help.execute(TestContext.of("author")).text(), help.execute(TestContext.of("/author")).text());
    }

    @Test
    void ignoresCaseOfCommandName() {
        registry.register(new AuthorCommand());

        assertEquals(help.execute(TestContext.of("author")).text(), help.execute(TestContext.of("AUTHOR")).text());
    }

    @Test
    void escapesDescriptionsInList() {
        String answer = help.execute(TestContext.of("")).text();

        assertTrue(answer.contains("help &lt;команда&gt;"));
    }

    @Test
    void separatesGroupsWithEmptyLine() {
        registry.register(new AuthorCommand());

        String answer = help.execute(TestContext.of("")).text();

        assertTrue(answer.contains("\n\n/author"));
    }

    @Test
    void groupsGoInFixedOrderNotInRegistrationOrder() {
        registry.register(new AuthorCommand());
        registry.register(new StartCommand(new MainMenu(registry)));

        String answer = help.execute(TestContext.of("")).text();

        assertTrue(answer.indexOf("/start") < answer.indexOf("/author"));
    }

    @Test
    void emptyGroupsAddNoExtraLines() {
        String answer = help.execute(TestContext.of("")).text();

        assertFalse(answer.contains("\n\n\n"));
    }

    @Test
    void commandWithoutGroupGoesToOther() {
        Assertions.assertEquals(CommandGroup.OTHER, new AuthorCommand().group());
    }

    @Test
    void escapesUnknownCommandName() {
        String answer = help.execute(TestContext.of("<b>")).text();

        assertTrue(answer.contains("<b>/&lt;b&gt;</b>"));
    }

    @Test
    void showsGroupTitles() {
        registry.register(new AuthorCommand());

        String answer = help.execute(TestContext.of("")).text();

        assertTrue(answer.contains("ОСНОВНЫЕ КОМАНДЫ"));
        assertTrue(answer.contains("ДРУГИЕ КОМАНДЫ"));
        assertFalse(answer.contains("ПУТЕВОДИТЕЛЬ"));
    }

    @Test
    void showsUsageHintInQuote() {
        String answer = help.execute(TestContext.of("")).text();

        assertTrue(answer.contains("<blockquote>"));
        assertTrue(answer.contains("/help link"));
        assertTrue(answer.contains("</blockquote>"));
    }
    @Test
    void unknownCommandMatchesDispatcherAndKeepsInputOnOneLine() {
        assertEquals(SystemMessages.unknownCommand("a & b"),
            help.execute(TestContext.of("/a\n& b")));
        assertTrue(help.execute(TestContext.of("/a\n& b")).text().contains("<b>/a &amp; b</b>"));
    }
}
