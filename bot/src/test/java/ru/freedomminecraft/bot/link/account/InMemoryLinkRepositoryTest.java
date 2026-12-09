package ru.freedomminecraft.bot.link.account;

public class InMemoryLinkRepositoryTest extends LinkRepositoryContractTest {
    @Override
    protected LinkRepository createRepository() {
        return new InMemoryLinkRepository();
    }
}
