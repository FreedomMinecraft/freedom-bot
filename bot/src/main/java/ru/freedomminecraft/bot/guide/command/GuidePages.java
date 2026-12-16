package ru.freedomminecraft.bot.guide.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;

final class GuidePages {
    private static final int PAGE_SIZE = 8;
    private static final String GUIDE_MENU = MainMenu.PREFIX + ":section." + MenuSection.GUIDE.name();
    static final String NO_DATA = "Данные сервера для путеводителя пока не получены.";

    private GuidePages() {}

    static Reply listReply(String text, List<List<InlineButton>> rows, boolean backToGuide) {
        if (backToGuide) {
            rows.add(List.of(new InlineButton(Emoji.BACK, "Назад", GUIDE_MENU)));
        }
        return rows.isEmpty() ? Reply.of(text) : Reply.withKeyboard(text, new InlineKeyboard(rows));
    }

    static void navigation(String kind, int page, int lastPage, List<List<InlineButton>> rows) {
        List<InlineButton> buttons = new ArrayList<>();
        if (page > 0) {
            buttons.add(new InlineButton(Emoji.ARROW_LEFT, "Предыдущая", GuideCallbacks.pageData(kind, page - 1)));
        }
        if (page < lastPage) {
            buttons.add(new InlineButton(Emoji.ARROW_RIGHT, "Следующая", GuideCallbacks.pageData(kind, page + 1)));
        }
        if (!buttons.isEmpty()) {
            rows.add(buttons);
        }
    }

    static int lastPage(int size) {
        return Math.max(0, size - 1) / PAGE_SIZE;
    }

    static <T> List<T> pageOf(List<T> items, int page) {
        int start = page * PAGE_SIZE;
        return items.subList(start, start + Math.min(PAGE_SIZE, items.size() - start));
    }

    static String normalized(String text) {
        return text.strip().replaceAll("(?U)\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static String shorten(String text, int limit) {
        return text.codePointCount(0, text.length()) <= limit
            ? text : text.substring(0, text.offsetByCodePoints(0, limit - 1)) + "...";
    }
}
