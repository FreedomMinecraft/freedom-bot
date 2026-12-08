package ru.freedomminecraft.bot.privacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import ru.freedomminecraft.bot.command.privacy.ConsentCommand;
import ru.freedomminecraft.bot.consent.ConsentRepository;
import ru.freedomminecraft.bot.dialog.DialogSessions;
import ru.freedomminecraft.bot.format.Emoji;
import ru.freedomminecraft.bot.format.Html;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.news.NewsCategory;
import ru.freedomminecraft.bot.subscription.SubscriptionRepository;

public class PersonalData {
    private final ConsentRepository consents;
    private final SubscriptionRepository subscriptions;
    private final LinkRepository links;
    private final LinkCodes codes;
    private final DialogSessions dialogs;

    public PersonalData(ConsentRepository consents, SubscriptionRepository subscriptions,
                        LinkRepository links, LinkCodes codes, DialogSessions dialogs) {
        this.consents = consents;
        this.subscriptions = subscriptions;
        this.links = links;
        this.codes = codes;
        this.dialogs = dialogs;
    }

    public String describe(long userId) {
        return Html.title(Emoji.BOOK, "МОИ ДАННЫЕ") + "\n\n"
            + Html.BULLET + "Telegram id: " + Html.code(String.valueOf(userId)) + "\n"
            + Html.BULLET + "Согласие на обработку: " + (consents.hasConsent(userId) ? "дано" : "не дано") + "\n"
            + Html.BULLET + "Подписки: " + subscriptionsText(userId) + "\n"
            + Html.BULLET + "Игровой аккаунт: " + linkText(userId) + "\n\n"
            + "Подробно: " + Html.link("политика обработки данных", ConsentCommand.POLICY_URL);
    }

    public void deleteAll(long userId) {
        dialogs.cancel(userId);
        codes.discard(userId);
        links.unlink(userId);
        for (NewsCategory category : subscriptions.categoriesOf(userId)) {
            subscriptions.unsubscribe(userId, category);
        }
        consents.revoke(userId);
    }

    private String subscriptionsText(long userId) {
        Set<NewsCategory> categories = subscriptions.categoriesOf(userId);
        if (categories.isEmpty()) {
            return "нет";
        }
        List<String> hashtags = new ArrayList<>();
        for (NewsCategory category : NewsCategory.values()) {
            if (categories.contains(category)) {
                hashtags.add(category.hashtag());
            }
        }
        return String.join(", ", hashtags);
    }

    private String linkText(long userId) {
        Optional<AccountLink> link = links.findByUser(userId);
        if (link.isEmpty()) {
            return "не привязан";
        }
        return Html.bold(link.get().nick()) + " (UUID " + Html.code(link.get().playerId().toString()) + ")";
    }
}
