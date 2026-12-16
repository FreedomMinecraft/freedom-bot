package ru.freedomminecraft.bot.news.subscription;

public class InMemorySubscriptionRepositoryTest extends SubscriptionRepositoryContractTest{
    @Override
    protected SubscriptionRepository createRepository() {
        return new InMemorySubscriptionRepository();
    }
}
