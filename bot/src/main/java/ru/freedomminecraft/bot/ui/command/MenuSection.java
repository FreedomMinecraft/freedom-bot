package ru.freedomminecraft.bot.ui.command;

import java.util.Optional;

import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;

public enum MenuSection {
    MAIN(Emoji.COMPASS, "Главное меню"),
    GUIDE(Emoji.BOOK, "Путеводитель"),
    ACCOUNT(Emoji.SHIELD, "Мой аккаунт");

    private final Emoji emoji;
    private final String name;

    MenuSection(Emoji emoji, String name){
        this.emoji = emoji;
        this.name = name;
    }

    public String title(){
        return Html.title(emoji, name.toUpperCase());
    }

    public String button() {
        return name;
    }

    public Emoji emoji() {
        return emoji;
    }

    public static Optional<MenuSection> find(String name){
        for (MenuSection section : values()){
            if (section.name().equals(name)){
                return Optional.of(section);
            }
        }
        return Optional.empty();
    }
}
