package ru.freedomminecraft.bot.privacy;

public class InMemoryConsentRepositoryTest extends ConsentRepositoryContractTest {
    @Override
    protected ConsentRepository createRepository() {
        return new InMemoryConsentRepository();
    }
}
