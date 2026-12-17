package ru.freedomminecraft.bot.ui.format;


public final class Html {
    public static final String BULLET = "▫️ ";
    private Html() {}

    public static String escape(String text){
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;");
    }
    /**Жирный текст*/
    public static String bold (String text) {
        return "<b>" + escape(text) + "</b>";
    }
    /**Моноширинный*/
    public static String code(String text) {
        return "<code>" + escape(text) + "</code>";
    }
    /**Ссылка в тексте*/
    public static String link (String text, String url) {
        return "<a href=\"" + escape(url).replace("\"", "&quot;") + "\">" + escape(text) + "</a>";
    }

    public static String title(Emoji emoji, String text) {
        return emoji.html() + " " + bold(text) + " " + emoji.html();
    }

    /** Курсив */
    public static String italic(String text) {
        return "<i>" + escape(text) + "</i>";
    }
    /** Цитата */
    public static String quote(String text) {
        return "<blockquote>" + escape(text) + "</blockquote>";
    }
    /** Подзаголовок с эмодзи */
    public static String subtitle(Emoji emoji, String text) {
        return emoji.html() + " " + bold(text);
    }
    /** Строка с эмодзи и маркером */
    public static String line(Emoji emoji, String text) {
        return emoji.html() + " • " + escape(text);
    }
    /** Строка с названием и выделенным значением */
    public static String field(Emoji emoji, String label, String value) {
        return line(emoji, label) + ": " + bold(value);
    }
}
