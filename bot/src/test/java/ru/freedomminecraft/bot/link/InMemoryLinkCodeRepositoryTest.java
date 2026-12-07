package ru.freedomminecraft.bot.link;

public class InMemoryLinkCodeRepositoryTest extends LinkCodeRepositoryContractTest {
    @Override
    protected LinkCodeRepository createRepository() {
        return new InMemoryLinkCodeRepository();
    }
}
