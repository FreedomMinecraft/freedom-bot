package ru.freedomminecraft.bot.link.code;

public class InMemoryLinkCodeRepositoryTest extends LinkCodeRepositoryContractTest {
    @Override
    protected LinkCodeRepository createRepository() {
        return new InMemoryLinkCodeRepository();
    }
}
