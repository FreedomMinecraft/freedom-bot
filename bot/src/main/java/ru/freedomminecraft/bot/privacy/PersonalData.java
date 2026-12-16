package ru.freedomminecraft.bot.privacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import ru.freedomminecraft.bot.privacy.command.ConsentCommand;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.news.NewsCategory;
import ru.freedomminecraft.bot.news.subscription.SubscriptionRepository;
import ru.freedomminecraft.bot.login.TrustedIpRepository;
import ru.freedomminecraft.bot.login.LoginConfirmation;

public class PersonalData {
    private final ConsentRepository consents;
    private final SubscriptionRepository subscriptions;
    private final LinkRepository links;
    private final LinkCodes codes;
    private final DialogSessions dialogs;
    private final TrustedIpRepository trustedIps;
    private final LoginConfirmation login;

    public PersonalData(ConsentRepository consents, SubscriptionRepository subscriptions,
                        LinkRepository links, LinkCodes codes, DialogSessions dialogs,
                        TrustedIpRepository trustedIps, LoginConfirmation login) {
        this.consents = consents;
        this.subscriptions = subscriptions;
        this.links = links;
        this.codes = codes;
        this.dialogs = dialogs;
        this.trustedIps = trustedIps;
        this.login = login;
    }

    public String describe(long userId) {
        return Html.title(Emoji.BOOK, "МОИ ДАННЫЕ") + "\n\n"
            + Html.line(Emoji.TELEGRAM, "Telegram ID: ") + Html.code(String.valueOf(userId)) + "\n"
            + Html.field(Emoji.LOCK, "Согласие на обработку", consents.hasConsent(userId) ? "дано" : "не дано") + "\n"
            + Html.line(Emoji.BELL, "Подписки: " + subscriptionsText(userId)) + "\n\n"
            + Html.line(Emoji.GAMEPAD, "Игровой аккаунт: ") + linkText(userId) + "\n"
            + Html.line(Emoji.GLOBE, "Подтверждённые IP: ") + trustedIpsText(userId) + "\n\n"
            + Html.subtitle(Emoji.SHIELD, "ПОСЛЕДНИЙ ЗАПРОС ВХОДА") + "\n\n"
            + login.describeAttempt(userId) + "\n\n"
            + Html.link("Политика обработки данных", ConsentCommand.POLICY_URL);
    }

    public void deleteAll(long userId) {
        dialogs.cancel(userId);
        codes.discard(userId);
        login.unlink(userId);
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
        return Html.bold(link.get().nick()) + "\n"
            + Html.line(Emoji.PLAYER, "UUID: ") + Html.code(link.get().playerId().toString());
    }

    private String trustedIpsText(long userId) {
        List<String> ips = trustedIps.findByUser(userId);
        if (ips.isEmpty()) {
            return "нет";
        }
        List<String> formatted = new ArrayList<>();
        for (String ip : ips) {
            formatted.add(Html.code(ip));
        }
        return String.join(", ", formatted);
    }
}
