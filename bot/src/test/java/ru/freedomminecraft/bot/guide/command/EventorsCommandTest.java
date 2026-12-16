package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.TestContext;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.command.basic.HelpCommand;
import ru.freedomminecraft.bot.guide.serverinfo.StaffGroup;
import ru.freedomminecraft.bot.guide.serverinfo.TeamMember;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EventorsCommandTest {
    private final EventorsCommand eventors = new EventorsCommand(List.of(
        new StaffGroup("Тестовая группа", List.of(new TeamMember("TestMember", List.of())))));

    @Test
    void nameIsEventors(){
        assertEquals("eventors", eventors.name());
    }

    @Test
    void startsWithTitle(){
        String answer = eventors.execute(TestContext.of("")).text();

        assertTrue(answer.startsWith(Emoji.PARTY.html()));
        assertTrue(answer.contains(Emoji.PLAYER.html() + " • TestMember"));
        assertTrue(answer.indexOf("ИВЕНТОРЫ FREEDOM") < answer.indexOf("TestMember"));
    }

    @Test
    void appearsInHelpAutomatically(){
        CommandRegistry registry = new CommandRegistry();
        registry.register(new HelpCommand(registry));
        registry.register(eventors);

        String helpAnswer = registry.find("help").get().execute(TestContext.of("")).text();

        assertTrue(helpAnswer.contains("/eventors — Ивенторы сервера"));
    }
}
