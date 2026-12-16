package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.StringJoiner;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.guide.serverinfo.Link;
import ru.freedomminecraft.bot.guide.serverinfo.StaffGroup;
import ru.freedomminecraft.bot.guide.serverinfo.TeamMember;
import ru.freedomminecraft.bot.ui.reply.Reply;

/**
 * Общая основа команд со списком людей по группам: /admins, /eventors, /media.
 * Порядок ответа задан здесь: заголовок, группы, подвал.
 * Наследник решает только, какие у него заголовок и подвал.
 */
public abstract class StaffCommand implements Command {
    private final List<StaffGroup> groups;

    protected StaffCommand(List<StaffGroup> groups) {
        this.groups = List.copyOf(groups);
    }

    /** Начало ответа в HTML. */
    protected abstract String header();

    /** Конец ответа в HTML. По умолчанию пусто. */
    protected String footer() {
        return "";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.GUIDE;
    }

    @Override
    public MenuSection section(){
        return MenuSection.GUIDE;
    }

    @Override
    public final Reply execute(CommandContext context) {
        StringBuilder text = new StringBuilder(header()).append("\n\n");
        if (groups.isEmpty()) {
            text.append("Список пока пуст.\n");
        }
        for (StaffGroup group : groups) {
            text.append(Html.bold(group.title())).append("\n");
            for (TeamMember member : group.members()) {
                text.append(Html.BULLET).append(Html.escape(member.nickname()));
                if (!member.links().isEmpty()) {
                    text.append(" — ").append(links(member.links()));
                }
                text.append("\n");
            }
            text.append("\n");
        }
        text.append(footer());
        return Reply.of(text.toString().strip());
    }

    private static String links(List<Link> links) {
        StringJoiner joiner = new StringJoiner(" · ");
        for (Link link : links) {
            joiner.add(Html.link(link.title(), link.url()));
        }
        return joiner.toString();
    }
}
