package ru.freedomminecraft.bot.guide.command;

import java.util.List;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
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
        StringBuilder text = new StringBuilder(header());
        boolean hasMembers = false;
        for (StaffGroup group : groups) {
            if (group.members().isEmpty()) {
                continue;
            }
            hasMembers = true;
            text.append("\n\n").append(Html.bold(group.title()));
            for (TeamMember member : group.members()) {
                text.append(member.links().isEmpty() ? "\n" : "\n\n")
                    .append(Html.line(Emoji.PLAYER, member.nickname()));
                for (Link link : member.links()) {
                    text.append("\n").append(GuideLinks.format(link.title(), link.url()));
                }
            }
        }
        if (!hasMembers) {
            text.append("\n\n").append(Html.italic("Список пока пуст."));
        }
        String support = footer();
        if (!support.isEmpty()) {
            text.append("\n\n").append(support);
        }
        return Reply.of(text.toString());
    }
}
