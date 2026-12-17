package ru.freedomminecraft.bot.news.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.news.NewsCategory;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.news.subscription.SubscriptionRepository;

public class SubscriptionMenu implements CallbackHandler {
    static final String OUTDATED = "Кнопка устарела. Откройте /subscribe ещё раз.";

    private final SubscriptionRepository subscriptions;

    public SubscriptionMenu(SubscriptionRepository subscriptions){
        this.subscriptions = subscriptions;
    }

    @Override
    public String prefix(){
        return "sub";
    }

    public Reply menuFor(long userId) {
        Set<NewsCategory> current = subscriptions.categoriesOf(userId);
        List<List<InlineButton>> rows = new ArrayList<>();
        for (NewsCategory category : NewsCategory.values()) {
            String state = current.contains(category) ? "Вкл." : "Выкл.";
            String label = category.displayName() + " · " + state;
            rows.add(List.of(new InlineButton(icon(category), label, callbackData(category.name()))));
        }

        String text = Html.title(Emoji.BELL, "ПОДПИСКИ") + "\n\n"
            + "Выберите, какие новости FREEDOM получать в личных сообщениях.\n\n"
            + Html.field(Emoji.MEGAPHONE, "Включено категорий", current.size() + " из " + rows.size()) + "\n\n"
            + Html.italic("Нажмите на категорию, чтобы включить или отключить уведомления.");
        return Reply.withKeyboard(text, new InlineKeyboard(rows));
    }

    private static Emoji icon(NewsCategory category) {
        return switch (category) {
            case IMPORTANT -> Emoji.MEGAPHONE;
            case EVENT -> Emoji.PARTY;
            case GIVEAWAY -> Emoji.GIFT;
        };
    }

    @Override
    public CallbackResult handle(CallbackContext context){
        NewsCategory category;
        try{
            category = NewsCategory.valueOf(context.payload());
        } catch (IllegalArgumentException e) {
            return CallbackResult.notice(OUTDATED);
        }

        long userId = context.userId();
        String notice;
        if (subscriptions.categoriesOf(userId).contains(category)){
            subscriptions.unsubscribe(userId, category);
            notice = category.displayName() + " — уведомления отключены.";
        } else {
            subscriptions.subscribe(userId, category);
            notice = category.displayName() + " — уведомления включены.";
        }
        return new CallbackResult(Optional.of(notice), Optional.of(menuFor(userId)));
    }
}
