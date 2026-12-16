package ru.freedomminecraft.bot.news.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.news.NewsCategory;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.Reply;
import ru.freedomminecraft.bot.news.subscription.InMemorySubscriptionRepository;
import ru.freedomminecraft.bot.news.subscription.SubscriptionRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SubscriptionMenuTest {
    private static final long USER_ID = 200L;
    private static final long OTHER_USER_ID = 201L;

    private SubscriptionRepository subscriptions;
    private SubscriptionMenu menu;

    @BeforeEach
    void setUp(){
        subscriptions = new InMemorySubscriptionRepository();
        menu = new SubscriptionMenu(subscriptions);
    }

    private static List<InlineButton> buttons(Reply reply){
        List<InlineButton> buttons = new ArrayList<>();
        for (List<InlineButton> row : reply.keyboard().orElseThrow().rows()){
            buttons.add(row.get(0));
        }
        return buttons;
    }

    private CallbackResult press(long userId, String payload){
        return menu.handle(new CallbackContext(100L, userId, 300, payload));
    }

    @Test
    void menuHasButtonForEveryCategory(){
        List<InlineButton> buttons = buttons(menu.menuFor(USER_ID));

        assertEquals(NewsCategory.values().length, buttons.size());
        assertEquals("sub:IMPORTANT", buttons.get(0).callbackData());
        assertEquals("sub:EVENT", buttons.get(1).callbackData());
        assertEquals("sub:GIVEAWAY", buttons.get(2).callbackData());
    }

    @Test
    void categoriesHaveThemedIcons() {
        List<InlineButton> buttons = buttons(menu.menuFor(USER_ID));

        assertEquals(Emoji.MEGAPHONE, buttons.get(0).emoji().orElseThrow());
        assertEquals(Emoji.PARTY, buttons.get(1).emoji().orElseThrow());
        assertEquals(Emoji.GIFT, buttons.get(2).emoji().orElseThrow());
    }

    @Test
    void counterTracksSubscriptionsOfCurrentUser() {
        assertTrue(menu.menuFor(USER_ID).text().contains("<b>0 из 3</b>"));
        press(USER_ID, "IMPORTANT");
        press(USER_ID, "EVENT");
        assertTrue(press(USER_ID, "GIVEAWAY").update().orElseThrow().text().contains("<b>3 из 3</b>"));
        assertTrue(press(USER_ID, "EVENT").update().orElseThrow().text().contains("<b>2 из 3</b>"));
        assertTrue(menu.menuFor(OTHER_USER_ID).text().contains("<b>0 из 3</b>"));
    }

    @Test
    void newUserSeesEverythingOff(){
        for (InlineButton button : buttons(menu.menuFor(USER_ID))){
            assertTrue(button.text().endsWith(" · Выкл."));
        }
    }

    @Test
    void menuShowsCurrentSubscriptions(){
        subscriptions.subscribe(USER_ID, NewsCategory.EVENT);

        List<InlineButton> buttons = buttons(menu.menuFor(USER_ID));

        assertEquals("Важное · Выкл.", buttons.get(0).text());
        assertEquals("Ивенты · Вкл.", buttons.get(1).text());
        assertEquals("Розыгрыши · Выкл.", buttons.get(2).text());
    }

    @Test
    void pressingButtonSubscribes(){
        press(USER_ID, "EVENT");

        assertEquals(Set.of(NewsCategory.EVENT), subscriptions.categoriesOf(USER_ID));
    }

    @Test
    void pressingAgainUnsubscribes(){
        press(USER_ID, "EVENT");
        press(USER_ID, "EVENT");

        assertTrue(subscriptions.categoriesOf(USER_ID).isEmpty());
    }

    @Test
    void pressRedrawsMenuWithNewState(){
        CallbackResult result = press(USER_ID, "GIVEAWAY");

        List<InlineButton> buttons = buttons(result.update().orElseThrow());
        assertEquals("Розыгрыши · Вкл.", buttons.get(2).text());
    }

    @Test
    void pressShowsWhatChanged(){
        assertEquals("Ивенты — уведомления включены.", press(USER_ID, "EVENT").notice().orElseThrow());
        assertEquals("Ивенты — уведомления отключены.", press(USER_ID, "EVENT").notice().orElseThrow());
    }

    @Test
    void pressChangesOnlyThatUser(){
        press(USER_ID, "IMPORTANT");

        assertTrue(subscriptions.categoriesOf(OTHER_USER_ID).isEmpty());
    }

    @Test
    void unknownCategoryMeansOutdatedButton(){
        CallbackResult result = press(USER_ID, "WEATHER");

        assertEquals(CallbackResult.notice(SubscriptionMenu.OUTDATED), result);
        assertTrue(subscriptions.categoriesOf(USER_ID).isEmpty());
    }
}
