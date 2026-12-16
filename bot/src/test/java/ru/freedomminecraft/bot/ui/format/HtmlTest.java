package ru.freedomminecraft.bot.ui.format;

import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class HtmlTest {
    @Test
    void escapesAngleBrackets(){
        assertEquals("help &lt;команда&gt;", Html.escape("help <команда>"));
    }

    @Test
    void escapesAmpersand(){
        assertEquals("Чат &amp; новости", Html.escape("Чат & новости"));
    }

    @Test
    void escapesAmpersandOnlyOnce(){
        assertEquals("&amp;lt;", Html.escape("&lt;"));
    }

    @Test
    void leavesPlainTextAsIs(){
        assertEquals("_CraftWoker_ - Модератор", Html.escape("_CraftWoker_ - Модератор"));
    }

    @Test
    void boldEscapesText() {
        assertEquals("<b>Модераторы &amp; хелперы</b>", Html.bold("Модераторы & хелперы"));
    }

    @Test
    void codeWrapsText() {
        assertEquals("<code>freedom.servop.ru</code>", Html.code("freedom.servop.ru"));
    }

    @Test
    void linkShowsTextAndHidesUrl() {
        assertEquals("<a href=\"https://t.me/test\">Канал</a>", Html.link("Канал", "https://t.me/test"));
    }

    @Test
    void linkEscapesUrl() {
        String link = Html.link("Сайт", "https://example.com/?a=1&b=\"2\"");

        assertTrue(link.contains("href=\"https://example.com/?a=1&amp;b=&quot;2&quot;\""));
    }

    @Test
    void titleIsBoldBetweenTwoEmoji() {
        String emoji = Emoji.BOOK.html();

        assertEquals(emoji + " <b>КОМАНДЫ</b> " + emoji, Html.title(Emoji.BOOK, "КОМАНДЫ"));
    }

    @Test
    void italicEscapesText() {
        assertEquals("<i>Игрок &amp; клан</i>",
            Html.italic("Игрок & клан"));
    }

    @Test
    void quoteEscapesText() {
        assertEquals("<blockquote>Клан &lt;Север&gt;</blockquote>",
            Html.quote("Клан <Север>"));
    }

    @Test
    void subtitleStartsWithEmoji() {
        assertEquals(Emoji.BOOK.html() + " <b>ОПИСАНИЕ</b>",
            Html.subtitle(Emoji.BOOK, "ОПИСАНИЕ"));
    }

    @Test
    void lineContainsEmojiAndBullet() {
        assertEquals(Emoji.WARNING.html() + " • Игрок &amp; клан",
            Html.line(Emoji.WARNING, "Игрок & клан"));
    }

    @Test
    void fieldHighlightsValue() {
        assertEquals(Emoji.PLAYER.html() + " • Никнейм: <b>Steve</b>",
            Html.field(Emoji.PLAYER, "Никнейм", "Steve"));
    }

    @Test
    void fieldEscapesLabelAndValue() {
        assertEquals(Emoji.FLAG.html() + " • Имя &amp; тег: <b>&lt;Север&gt;</b>",
            Html.field(Emoji.FLAG, "Имя & тег", "<Север>"));
    }
}
